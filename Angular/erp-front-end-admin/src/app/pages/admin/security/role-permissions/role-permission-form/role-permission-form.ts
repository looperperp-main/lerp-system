import {
  Component,
  EventEmitter,
  Input,
  OnChanges,
  Output,
  SimpleChanges,
  computed,
  signal,
} from '@angular/core';
import { DialogModule } from 'primeng/dialog';
import { ButtonModule } from 'primeng/button';
import { InputText } from 'primeng/inputtext';
import { MessageService } from 'primeng/api';
import { EMPTY, Observable, concat, forkJoin } from 'rxjs';
import { expand, map, reduce, toArray } from 'rxjs/operators';
import { RoleModel } from '../../../../cadastros/roles/roles/role.model';
import { PermissionModel } from '../../../../cadastros/permission/permission.model';
import { RolePermissionsService } from '../role-permission.service';
import { PermissionService } from '../../../../cadastros/permission/permission.service';

/** Teto de página do auth-service (spring.data.web.pageable.max-page-size). */
const TAMANHO_PAGINA = 100;

export interface GrupoPermissoes {
  domain: string;
  permissoes: PermissionModel[];
}

@Component({
  selector: 'app-role-permissions-form',
  standalone: true,
  imports: [DialogModule, ButtonModule, InputText],
  templateUrl: './role-permission-form.html',
  styleUrl: './role-permission-form.scss',
})
export class RolePermissionsForm implements OnChanges {
  @Input() visible: boolean = false;
  @Input() role!: RoleModel;
  @Output() visibleChange = new EventEmitter<boolean>();
  @Output() save = new EventEmitter<void>();

  permissoes = signal<PermissionModel[]>([]);
  selecionadas = signal<ReadonlySet<string>>(new Set());
  busca = signal('');
  loading = signal(false);
  saving = signal(false);

  /** Permissões que a role já tinha ao abrir: base para saber o que adicionar e o que remover. */
  private originais = new Set<string>();

  grupos = computed<GrupoPermissoes[]>(() => {
    const termo = this.busca().trim().toLowerCase();
    const porDominio = new Map<string, PermissionModel[]>();
    for (const p of this.permissoes()) {
      if (termo && !`${p.domain} ${p.code} ${p.description}`.toLowerCase().includes(termo))
        continue;
      porDominio.set(p.domain, [...(porDominio.get(p.domain) ?? []), p]);
    }
    return [...porDominio.keys()].sort().map((domain) => ({
      domain,
      permissoes: porDominio.get(domain)!.sort((a, b) => a.code.localeCompare(b.code)),
    }));
  });

  constructor(
    private rolePermissionsService: RolePermissionsService,
    private permissionService: PermissionService,
    private messageService: MessageService,
  ) {}

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['visible']?.currentValue === true) {
      this.busca.set('');
      this.loadData();
    }
  }

  loadData() {
    if (!this.role.id) return;
    this.loading.set(true);
    this.permissoes.set([]);

    forkJoin({
      todas: this.todasAsPermissoes(),
      daRole: this.rolePermissionsService.getPermissionsByRole(this.role.id),
    }).subscribe({
      next: ({ todas, daRole }) => {
        this.originais = new Set(daRole.map((p) => p.id!));
        this.selecionadas.set(new Set(this.originais));
        this.permissoes.set(todas);
        this.loading.set(false);
      },
      error: () => {
        this.showError('Erro ao carregar permissões');
        this.loading.set(false);
      },
    });
  }

  marcadas(grupo: GrupoPermissoes): number {
    return grupo.permissoes.filter((p) => this.selecionadas().has(p.id!)).length;
  }

  alternar(permissoes: PermissionModel[], marcar: boolean) {
    const novas = new Set(this.selecionadas());
    for (const p of permissoes) {
      if (marcar) novas.add(p.id!);
      else novas.delete(p.id!);
    }
    this.selecionadas.set(novas);
  }

  hideDialog() {
    this.visible = false;
    this.visibleChange.emit(this.visible);
  }

  onSave() {
    const roleId = this.role.id;
    if (!roleId) return;

    const atuais = this.selecionadas();
    const adicionar = [...atuais].filter((id) => !this.originais.has(id));
    const chamadas: Observable<void>[] = [...this.originais]
      .filter((id) => !atuais.has(id))
      .map((id) => this.rolePermissionsService.removePermissionFromRole(roleId, id));
    if (adicionar.length) {
      chamadas.push(
        this.rolePermissionsService.assignPermissionsToRole(roleId, {
          roleId,
          permissionIds: adicionar,
        }),
      );
    }

    this.saving.set(true);
    concat(...chamadas)
      .pipe(toArray())
      .subscribe({
        next: () => {
          this.messageService.add({
            severity: 'success',
            summary: 'Sucesso',
            detail: 'Permissões salvas na Role!',
          });
          this.saving.set(false);
          this.save.emit();
          this.hideDialog();
        },
        error: () => {
          this.showError('Erro ao salvar atribuições');
          this.saving.set(false);
          // Parte das chamadas pode ter sido aplicada: recarrega para mostrar o estado real.
          this.loadData();
        },
      });
  }

  private todasAsPermissoes(): Observable<PermissionModel[]> {
    const pagina = (n: number) =>
      this.permissionService
        .getPermissions(n, TAMANHO_PAGINA)
        .pipe(map((resposta) => ({ n, resposta })));
    return pagina(0).pipe(
      expand(({ n, resposta }) => (n + 1 < resposta.totalPages ? pagina(n + 1) : EMPTY)),
      reduce(
        (todas, { resposta }) => todas.concat(resposta.content ?? []),
        [] as PermissionModel[],
      ),
    );
  }

  private showError(msg: string) {
    this.messageService.add({ severity: 'error', summary: 'Erro', detail: msg });
  }
}
