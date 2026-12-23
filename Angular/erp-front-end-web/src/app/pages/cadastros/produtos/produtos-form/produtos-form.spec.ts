import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MessageService } from 'primeng/api';

import { ProdutosForm } from './produtos-form';

// jsdom não tem ResizeObserver e o PrimeNG (Tabs) usa
(globalThis as any).ResizeObserver ??= class {
  observe() {}
  unobserve() {}
  disconnect() {}
};

describe('ProdutosForm', () => {
  let component: ProdutosForm;
  let fixture: ComponentFixture<ProdutosForm>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProdutosForm],
      providers: [provideHttpClient(), provideHttpClientTesting(), MessageService],
    }).compileComponents();

    fixture = TestBed.createComponent(ProdutosForm);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges(); // dispara ngOnInit (consulta o regime do emitente)
  });

  function responderRegime(crt: string): void {
    http
      .expectOne((r) => r.url.endsWith('/api/v1/estabelecimentos/proprio'))
      .flush({
        pessoaId: 'p1',
        crt,
      });
  }

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('regime normal: classTrib e CST do IBS/CBS obrigatórios, CSOSN opcional', () => {
    responderRegime('REGIME_NORMAL');

    expect(component.form.get('classTrib')?.hasError('required')).toBe(true);
    expect(component.form.get('cstIbsCbs')?.hasError('required')).toBe(true);
    expect(component.form.get('csosn')?.hasError('required')).toBe(false);
  });

  it('Simples Nacional + mercadoria: CSOSN obrigatório, classTrib e CST opcionais', () => {
    responderRegime('SIMPLES_NACIONAL');

    expect(component.form.get('csosn')?.hasError('required')).toBe(true);
    expect(component.form.get('classTrib')?.hasError('required')).toBe(false);
    expect(component.form.get('cstIbsCbs')?.hasError('required')).toBe(false);
  });

  it('Simples Nacional + serviço: continua exigindo classTrib e CST (NFS-e não muda)', () => {
    responderRegime('SIMPLES_NACIONAL');
    component.form.get('tipo')?.setValue('SERVICO');

    expect(component.form.get('classTrib')?.hasError('required')).toBe(true);
    expect(component.form.get('cstIbsCbs')?.hasError('required')).toBe(true);
    expect(component.form.get('csosn')?.hasError('required')).toBe(false);
  });

  it('cClassTrib: lista só para serviço e só se o valor atual estiver nela', () => {
    http
      .expectOne((r) => r.url.endsWith('/fiscal/cclasstrib'))
      .flush([{ codigo: '000001', nome: 'Integral' }]);

    expect(component.usarListaCClassTrib).toBe(false); // mercadoria
    component.form.get('tipo')?.setValue('SERVICO');
    expect(component.usarListaCClassTrib).toBe(true);
    component.form.get('classTrib')?.setValue('999999');
    expect(component.usarListaCClassTrib).toBe(false);
  });

  it('falha ao consultar o regime: mantém as regras do regime normal', () => {
    http
      .expectOne((r) => r.url.endsWith('/api/v1/estabelecimentos/proprio'))
      .flush(null, { status: 404, statusText: 'Not Found' });

    expect(component.form.get('classTrib')?.hasError('required')).toBe(true);
  });
});
