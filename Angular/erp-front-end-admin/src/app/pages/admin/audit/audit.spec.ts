import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Audit } from './audit';
import { AuditService } from './audit.service';

describe('Audit', () => {
  let component: Audit;
  let fixture: ComponentFixture<Audit>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Audit]
    })
    .compileComponents();

    fixture = TestBed.createComponent(Audit);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('não consulta a API com ID de usuário inválido', () => {
    const service = TestBed.inject(AuditService);
    const spy = vi.spyOn(service, 'getLogs');

    component.filtros = { actorUserId: 'abc' };
    component.filtrar();

    expect(spy).not.toHaveBeenCalled();
  });
});
