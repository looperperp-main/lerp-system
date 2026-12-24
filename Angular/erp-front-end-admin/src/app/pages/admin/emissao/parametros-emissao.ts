import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { ButtonDirective } from 'primeng/button';
import { environment } from '../../../../environments/environment';

export interface Parametros {
  versaoLeiaute: string | null;
  sefinHomologacao: string | null;
  sefinProducao: string | null;
  ambiente: string | null;
}

interface Resposta {
  valores: Parametros;
  padroes: Parametros;
}

const VAZIO: Parametros = {
  versaoLeiaute: null,
  sefinHomologacao: null,
  sefinProducao: null,
  ambiente: null,
};

/** Parâmetros globais de emissão (ADN e ambiente): valem para todos os clientes, sem redeploy. */
@Component({
  selector: 'app-parametros-emissao',
  standalone: true,
  imports: [FormsModule, ButtonDirective],
  template: `
    <div class="p-2 lg:p-6 bg-[#FDFBF7] min-h-screen font-sans text-gray-800">
      <h1 class="text-xl lg:text-2xl font-bold text-gray-900">Parâmetros de emissão</h1>
      <p class="text-gray-500 text-sm mt-1 mb-6">
        Valem para todos os clientes. Campo vazio usa o padrão do servidor.
      </p>

      @if (loading()) {
        <p class="text-gray-500 text-sm">Carregando...</p>
      } @else if (carregado()) {
        <form
          class="bg-white p-5 rounded-2xl shadow-sm border border-gray-100 max-w-2xl flex flex-col gap-4"
          (ngSubmit)="salvar()"
        >
          <label class="flex flex-col gap-1 text-sm font-medium">
            Ambiente de emissão (NF-e e NFS-e)
            <select
              name="ambiente"
              class="border border-gray-200 rounded-lg p-2 font-normal"
              [(ngModel)]="form.ambiente"
            >
              <option [ngValue]="null">Padrão do servidor</option>
              <option value="HOMOLOGACAO">Homologação</option>
              <option value="PRODUCAO">Produção</option>
            </select>
          </label>
          @if (form.ambiente === 'PRODUCAO') {
            <label class="flex items-start gap-2 text-sm text-red-700">
              <input type="checkbox" name="confirmaProducao" [(ngModel)]="confirmaProducao" />
              Confirmo que as notas passam a ter valor fiscal para todos os clientes.
            </label>
          }
          <label class="flex flex-col gap-1 text-sm font-medium">
            Versão do leiaute da NFS-e
            <input
              name="versaoLeiaute"
              class="border border-gray-200 rounded-lg p-2 font-normal"
              [placeholder]="padroes().versaoLeiaute ?? ''"
              [(ngModel)]="form.versaoLeiaute"
            />
          </label>
          <label class="flex flex-col gap-1 text-sm font-medium">
            URL do Sefin Nacional (homologação)
            <input
              name="sefinHomologacao"
              type="url"
              class="border border-gray-200 rounded-lg p-2 font-normal"
              [placeholder]="padroes().sefinHomologacao ?? ''"
              [(ngModel)]="form.sefinHomologacao"
            />
          </label>
          <label class="flex flex-col gap-1 text-sm font-medium">
            URL do Sefin Nacional (produção)
            <input
              name="sefinProducao"
              type="url"
              class="border border-gray-200 rounded-lg p-2 font-normal"
              [placeholder]="padroes().sefinProducao ?? ''"
              [(ngModel)]="form.sefinProducao"
            />
          </label>
          <div>
            @if (podeSalvar()) {
              <button
                pButton
                type="submit"
                label="Salvar"
                class="p-button-sm"
                [loading]="salvando()"
              ></button>
            }
          </div>
        </form>
      }

      @if (erro()) {
        <p class="mt-4 text-sm text-red-700">{{ erro() }}</p>
      }
      @if (sucesso()) {
        <p class="mt-4 text-sm text-green-700">Parâmetros salvos.</p>
      }
    </div>
  `,
})
export class ParametrosEmissao implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/emissao/parametros`;

  form: Parametros = { ...VAZIO };
  confirmaProducao = false;
  readonly padroes = signal<Parametros>(VAZIO);
  readonly loading = signal(true);
  readonly carregado = signal(false);
  readonly salvando = signal(false);
  readonly sucesso = signal(false);
  readonly erro = signal('');

  ngOnInit(): void {
    this.http.get<Resposta>(this.url).subscribe({
      next: (r) => this.aplicar(r),
      error: (e) => {
        this.loading.set(false);
        this.erro.set(e?.error?.message || 'Não foi possível carregar os parâmetros.');
      },
    });
  }

  /** Produção só é salva depois de confirmada. */
  podeSalvar(): boolean {
    return this.form.ambiente !== 'PRODUCAO' || this.confirmaProducao;
  }

  salvar(): void {
    if (!this.podeSalvar() || this.salvando()) return;
    this.salvando.set(true);
    this.sucesso.set(false);
    this.erro.set('');
    this.http.put<Resposta>(this.url, this.form).subscribe({
      next: (r) => {
        this.aplicar(r);
        this.salvando.set(false);
        this.sucesso.set(true);
      },
      error: (e) => {
        this.salvando.set(false);
        this.erro.set(e?.error?.message || 'Não foi possível salvar os parâmetros.');
      },
    });
  }

  private aplicar(r: Resposta): void {
    this.form = { ...r.valores };
    this.confirmaProducao = r.valores.ambiente === 'PRODUCAO';
    this.padroes.set(r.padroes);
    this.carregado.set(true);
    this.loading.set(false);
  }
}
