import { chromium } from '@playwright/test';
import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import assert from 'node:assert/strict';
const env=Object.fromEntries(readFileSync(new URL('../../.env',import.meta.url),'utf8').split(/\r?\n/).filter(l=>l&&!l.startsWith('#')).map(l=>{const i=l.indexOf('=');return [l.slice(0,i),l.slice(i+1)];}));
const origin='http://localhost:4200';
async function eventually(fn,label,seconds=120){const deadline=Date.now()+seconds*1000;let last;while(Date.now()<deadline){try{return await fn();}catch(e){last=e;await new Promise(r=>setTimeout(r,2000));}}throw new Error(label+': '+last?.message);}
await eventually(async()=>{assert.equal((await fetch('http://localhost:8080/realms/banco-cloud/.well-known/openid-configuration')).status,200);assert.equal((await fetch(origin)).status,200);},'Arranque',300);
const browser=await chromium.launch({headless:true});
async function login(username,password){
 const context=await browser.newContext();const page=await context.newPage();await page.goto(origin);
 await page.getByRole('button',{name:/Ingresar a mi cuenta/}).click();
 await page.locator('#username').fill(username);await page.locator('#password').fill(password);
 const tokenResponse=page.waitForResponse(r=>r.url().includes('/protocol/openid-connect/token')&&r.request().method()==='POST');
 await page.locator('#kc-login').click();const token=(await (await tokenResponse).json()).access_token;assert.ok(token);
 await page.waitForURL(username==='admin.demo'?'**/admin/beneficios':'**/estado');
 return {token,page};
}
async function api(token,path,method='GET',body,expected=200,base=origin){
 const headers=token?{Authorization:'Bearer '+token}:{};if(body!==undefined)headers['Content-Type']='application/json';
 const response=await fetch(base+path,{method,headers,body:body===undefined?undefined:JSON.stringify(body)});
 const text=await response.text();
 assert.equal(response.status,expected,method+' '+path+': '+(response.ok?'':text));return text?JSON.parse(text):null;
}
try{
 const admin=await login('admin.demo',env.DEMO_ADMIN_PASSWORD);
 const client=await login('cliente.demo',env.DEMO_CLIENT_PASSWORD);
 await api(null,'/api/analitica','GET',undefined,401);
 await api(client.token,'/api/analitica','GET',undefined,403);
 await api(client.token,'/api/usuarios/me','POST',undefined,200);
 const sub=JSON.parse(Buffer.from(client.token.split('.')[1],'base64url')).sub;
 await api(admin.token,'/api/usuarios/'+sub+'/aprobar','PATCH');
 const benefit=await api(admin.token,'/api/beneficios','POST',{nombre:'Prueba EP5 '+Date.now(),descripcion:'Evidencia automática',descuento:15},201);
 await api(client.token,'/api/inscripciones','POST',{beneficioId:benefit.id},201);
 await eventually(async()=>{const summary=await api(admin.token,'/api/analitica');assert.ok(summary.beneficiosMasSolicitados.some(b=>b.beneficio_id===benefit.id&&b.total===1));assert.ok(summary.notificacionesRegistradas>=1);assert.ok(summary.eventosAuditados>=2);},'Kafka y RabbitMQ');
 await admin.page.goto(origin+'/admin/analitica');await admin.page.getByRole('heading',{name:'Analítica de beneficios'}).waitFor();
 const adminBase='http://localhost:8086';
 await api(client.token,'/api/admin/kafka/topics','GET',undefined,403,adminBase);
 const name='banco.prueba.'+Date.now();
 await api(admin.token,'/api/admin/kafka/topics','POST',{name,partitions:2,replicas:3,retentionMs:60000,cleanupPolicy:'delete'},200,adminBase);
 await api(admin.token,'/api/admin/kafka/topics/'+name,'PATCH',{partitions:3,retentionMs:120000},200,adminBase);
 const described=await api(admin.token,'/api/admin/kafka/topics/'+name,'GET',undefined,200,adminBase);assert.equal(described.partitions.length,3);assert.equal(described.config['retention.ms'],'120000');
 for(const group of ['banco-analitica-v1','banco-auditoria-v1']){
  await eventually(async()=>{const g=await api(admin.token,'/api/admin/kafka/groups/'+group,'GET',undefined,200,adminBase);assert.ok(g.members.length);assert.ok(g.offsets.length);assert.ok(g.offsets.every(o=>o.lag===0));},'Grupo '+group);
 }
 await api(admin.token,'/api/admin/kafka/topics/'+name,'DELETE',undefined,200,adminBase);
 await api(admin.token,'/api/admin/rabbit/queues','POST',{name},200,adminBase);
 await api(admin.token,'/api/admin/rabbit/exchanges','POST',{name,type:'direct'},200,adminBase);
 const binding={queue:name,exchange:name,routingKey:'test'};
 await api(admin.token,'/api/admin/rabbit/bindings','POST',binding,200,adminBase);
 await api(admin.token,'/api/admin/rabbit/bindings','DELETE',binding,200,adminBase);
 await api(admin.token,'/api/admin/rabbit/queues/'+name,'DELETE',undefined,200,adminBase);
 await api(admin.token,'/api/admin/rabbit/exchanges/'+name,'DELETE',undefined,200,adminBase);
 // Mensajes defectuosos deliberados: solo contra el laboratorio Compose local.
 execFileSync('docker',['compose','exec','-T','kafka1','kafka-console-producer','--bootstrap-server','kafka1:9092','--topic','banco.beneficios.v1'],{input:'invalid-json-ep5\n',stdio:['pipe','ignore','pipe']});
 const dead=execFileSync('docker',['compose','exec','-T','kafka1','kafka-console-consumer','--bootstrap-server','kafka1:9092','--topic','banco.beneficios.v1.DLT','--from-beginning','--max-messages','1','--timeout-ms','60000'],{encoding:'utf8',timeout:70000});assert.ok(dead.includes('invalid-json-ep5'));
 const rabbitHeaders={Authorization:'Basic '+Buffer.from('banco:'+env.RABBITMQ_PASSWORD).toString('base64'),'Content-Type':'application/json'};
 const poison=await fetch('http://localhost:15672/api/exchanges/%2F/banco.notificaciones/publish',{method:'POST',headers:rabbitHeaders,body:JSON.stringify({properties:{content_type:'application/json'},routing_key:'inscripcion.creada',payload:'invalid-json-ep5',payload_encoding:'string'})});assert.ok(poison.ok);assert.equal((await poison.json()).routed,true);
 await eventually(async()=>{const response=await fetch('http://localhost:15672/api/queues/%2F/banco.notificaciones.inscripciones.dlq',{headers:rabbitHeaders});assert.ok(response.ok);assert.ok((await response.json()).messages>=1);},'DLQ RabbitMQ');
 const after=await api(admin.token,'/api/beneficios','POST',{nombre:'Después del error',descripcion:'El consumidor sigue funcionando',descuento:5},201);
 await eventually(async()=>{const summary=await api(admin.token,'/api/analitica');assert.ok(summary.eventos.find(e=>e.tipo==='BENEFICIO_CREADO')?.total>=2);},'Continuidad tras DLT');
 console.log('PASS: login PKCE, JWT 401/403, negocio, dos topics, grupos/lag, analítica, RabbitMQ, administración, DLT/DLQ y continuidad.');
}finally{await browser.close();}
