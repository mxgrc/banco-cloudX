import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { AnalyticsPage } from './analytics';
import { describe, it, expect, beforeEach, afterEach } from 'vitest';
describe('Analítica',()=>{
 let http:HttpTestingController;
 beforeEach(()=>{TestBed.configureTestingModule({providers:[provideHttpClient(),provideHttpClientTesting()]});http=TestBed.inject(HttpTestingController);});
 afterEach(()=>http.verify());
 it('muestra resultados reales de la API',async()=>{
  const fixture=TestBed.createComponent(AnalyticsPage);
  http.expectOne('/api/analitica').flush({eventos:[{tipo:'INSCRIPCION_CREADA',total:3}],beneficiosMasSolicitados:[],notificacionesRegistradas:3,eventosAuditados:3});
  await fixture.whenStable();fixture.detectChanges();
  expect(fixture.nativeElement.textContent).toContain('Inscripciones: 3');
  expect(fixture.componentInstance.loading()).toBe(false);
 });
 it('informa error y permite reintentar',async()=>{
  const fixture=TestBed.createComponent(AnalyticsPage);
  http.expectOne('/api/analitica').flush({}, {status:503,statusText:'Unavailable'});
  await fixture.whenStable();fixture.detectChanges();
  expect(fixture.componentInstance.error()).toContain('No se pudo');
  const retry=fixture.componentInstance.load();
  http.expectOne('/api/analitica').flush({eventos:[],beneficiosMasSolicitados:[],notificacionesRegistradas:0,eventosAuditados:0});
  await retry;expect(fixture.componentInstance.error()).toBe('');
 });
});
