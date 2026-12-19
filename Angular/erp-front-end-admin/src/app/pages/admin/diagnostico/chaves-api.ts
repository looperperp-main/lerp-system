import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { TableModule } from 'primeng/table';
import { ButtonDirective } from 'primeng/button';
import { environment } from '../../../../environments/environment';

interface EventoChaveApi {
  id: string;
  evento: string;
  severidade: 'CRITICO' | 'ATENCAO' | 'INFO';
  recebidoEm: string;
  payload: string | null;
}

const ROTULOS: Record<string, string> = {
  ACCESS_TOKEN_EXPIRING_SOON: 'Chave expirando em breve',
  ACCESS_TOKEN_EXPIRED: 'Chave expirada',
  ACCESS_TOKEN_DISABLED: 'Chave desabilitada',
  ACCESS_TOKEN_DELETED: 'Chave excluída',
  ACCESS_TOKEN_CREATED: 'Chave criada',
  ACCESS_TOKEN_ENABLED: 'Chave habilitada',
};

const MOTIVOS: Record<string, string> = {
  MANUAL: 'Desativada manualmente',
  EXPIRED: 'Expirada',
};

/** Eventos de chave de API do Asaas recebidos por webhook no auth-service. */
@Component({
  selector: 'app-chaves-api',
  standalone: true,
  imports: [CommonModule, TableModule, ButtonDirective],
  template: `
    <div class="p-2 lg:p-6 bg-[#FDFBF7] min-h-screen font-sans text-gray-800">
      <div class="flex items-center justify-between mb-6">
        <div>
          <h1 class="text-xl lg:text-2xl font-bold text-gray-900">Chaves de API (Asaas)</h1>
          <p class="text-gray-500 text-sm mt-1">
            Avisos do Asaas sobre a chave de API: expirando, expirada ou desabilitada.
          </p>
        </div>
        <button
          pButton
          type="button"
          icon="pi pi-refresh"
          label="Atualizar"
          class="p-button-sm p-button-outlined"
          [disabled]="loading()"
          (click)="carregar()"
        ></button>
      </div>

      @if (erro()) {
        <div class="mb-4 p-3 rounded-lg bg-red-50 text-red-700 text-sm">
          Não foi possível carregar os eventos. Tente novamente.
        </div>
      }

      <div class="bg-white p-5 rounded-2xl shadow-sm border border-gray-100">
        <p-table [value]="eventos()" [loading]="loading()" styleClass="p-datatable-sm text-sm">
          <ng-template pTemplate="header">
            <tr>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Evento</th>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Chave</th>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Motivo</th>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Validade</th>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Gravidade</th>
              <th class="text-xs uppercase text-gray-400 font-semibold pb-3">Recebido em</th>
            </tr>
          </ng-template>
          <ng-template pTemplate="body" let-e>
            <tr class="hover:bg-gray-50 border-b border-gray-50 transition-colors">
              <td class="py-3 text-gray-800 font-medium">{{ rotulo(e.evento) }}</td>
              <td class="py-3 text-gray-600">{{ detalhe(e).nome }}</td>
              <td class="py-3 text-gray-600">{{ detalhe(e).motivo }}</td>
              <td class="py-3 text-gray-600">{{ detalhe(e).validade }}</td>
              <td class="py-3">
                <span [class]="'px-2 py-1 rounded text-xs font-medium ' + classe(e.severidade)">
                  {{ textoSeveridade(e.severidade) }}
                </span>
              </td>
              <td class="py-3 text-gray-600">{{ e.recebidoEm | date: 'dd/MM/yyyy HH:mm' }}</td>
            </tr>
          </ng-template>
          <ng-template pTemplate="emptymessage">
            <tr>
              <td colspan="6" class="text-center py-6 text-gray-500">
                Nenhum aviso de chave de API recebido.
              </td>
            </tr>
          </ng-template>
        </p-table>
      </div>
    </div>
  `,
})
export class ChavesApi implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/auth/diagnostics/chaves-api`;

  readonly eventos = signal<EventoChaveApi[]>([]);
  readonly loading = signal(true);
  readonly erro = signal(false);

  ngOnInit(): void {
    this.carregar();
  }

  carregar(): void {
    this.loading.set(true);
    this.erro.set(false);
    this.http.get<EventoChaveApi[]>(this.url).subscribe({
      next: (res) => {
        this.eventos.set(res ?? []);
        this.loading.set(false);
      },
      error: () => {
        this.erro.set(true);
        this.loading.set(false);
      },
    });
  }

  rotulo(evento: string): string {
    return ROTULOS[evento] ?? evento;
  }

  /** Extrai nome, motivo e validade do payload do Asaas; "—" quando ausente ou ilegível. */
  detalhe(e: EventoChaveApi): { nome: string; motivo: string; validade: string } {
    const vazio = { nome: '—', motivo: '—', validade: '—' };
    if (!e.payload) return vazio;
    try {
      const t = JSON.parse(e.payload)?.accessToken;
      if (!t) return vazio;
      const motivo = t.disabledReason as string | null;
      const exp = t.expirationDate as string | null; // "2027-05-31 00:00:00"
      const m = exp?.match(/^(\d{4})-(\d{2})-(\d{2})/);
      return {
        nome: t.name ?? '—',
        motivo: motivo ? (MOTIVOS[motivo] ?? motivo) : '—',
        validade: m ? `${m[3]}/${m[2]}/${m[1]}` : '—',
      };
    } catch {
      return vazio; // payload truncado (>4000) ou inválido
    }
  }

  textoSeveridade(s: string): string {
    return s === 'CRITICO' ? 'Crítico' : s === 'ATENCAO' ? 'Atenção' : 'Informativo';
  }

  classe(s: string): string {
    return s === 'CRITICO'
      ? 'bg-red-100 text-red-700'
      : s === 'ATENCAO'
        ? 'bg-yellow-100 text-yellow-700'
        : 'bg-gray-100 text-gray-600';
  }
}
