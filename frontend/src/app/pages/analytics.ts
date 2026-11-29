import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
export interface AnalyticsSummary {
 eventos: {tipo:string;total:number}[];
 beneficiosMasSolicitados: {beneficio_id:string;total:number}[];
 notificacionesRegistradas:number;
 eventosAuditados:number;
}
@Component({selector:'app-analytics',template:`
 <header class="page-header"><div><p class="eyebrow">ACTIVIDAD DEL PORTAL</p><h1>Analítica de beneficios</h1>
 <p>Inscripciones y cambios recibidos. Los datos pueden tardar unos segundos en actualizarse.</p></div>
 <button class="button primary" (click)="load()" [disabled]="loading()">{{loading()?'Cargando…':'Actualizar'}}</button></header>
 @if(error()){<p class="notice error" role="alert">{{error()}}</p>}
 @if(data();as d){
 <section class="card"><h2>Actividad registrada</h2>
 @for(e of d.eventos;track e.tipo){<p>{{label(e.tipo)}}: <strong>{{e.total}}</strong></p>}
 @empty{<p>Todavía no se han recibido eventos.</p>}
 <p>Notificaciones registradas: <strong>{{d.notificacionesRegistradas}}</strong></p>
 <p>Eventos auditados: <strong>{{d.eventosAuditados}}</strong></p></section>
 <section class="card"><h2>Beneficios con más inscripciones</h2>
 <table><thead><tr><th>Identificador del beneficio</th><th>Inscripciones</th></tr></thead><tbody>
 @for(b of d.beneficiosMasSolicitados;track b.beneficio_id){<tr><td>{{b.beneficio_id}}</td><td>{{b.total}}</td></tr>}
 @empty{<tr><td colspan="2">Sin inscripciones registradas.</td></tr>}
 </tbody></table></section>}
 `})
export class AnalyticsPage {
 private readonly http=inject(HttpClient);
 readonly data=signal<AnalyticsSummary|null>(null);readonly loading=signal(false);readonly error=signal('');
 constructor(){void this.load();}
 label(type:string):string{return ({BENEFICIO_CREADO:'Beneficios creados',BENEFICIO_ACTUALIZADO:'Cambios en beneficios',INSCRIPCION_CREADA:'Inscripciones'} as Record<string,string>)[type]??type;}
 async load():Promise<void>{this.loading.set(true);this.error.set('');try{this.data.set(await firstValueFrom(this.http.get<AnalyticsSummary>(environment.apiBase+'/analitica')));}catch{this.error.set('No se pudo actualizar la analítica. Inténtalo nuevamente.');}finally{this.loading.set(false);}}
}
