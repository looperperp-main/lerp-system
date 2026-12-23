import {
  Component,
  EventEmitter,
  inject,
  Input,
  OnChanges,
  OnInit,
  Output,
  signal,
  SimpleChanges,
} from '@angular/core';
import {
  Produto,
  ProdutoEstoqueConfigDTO,
  ProdutoFornecedorDTO,
  ProdutoPrecoDTO,
} from '../produto.model';
import {
  FormArray,
  FormBuilder,
  FormGroup,
  FormsModule,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ProdutoService } from '../produto.service';
import { EstabelecimentoService } from '../../estabelecimento/estabelecimento.service';
import { Checkbox } from 'primeng/checkbox';
import { Select } from 'primeng/select';
import { ButtonDirective } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { DatePicker } from 'primeng/datepicker';
import { InputNumberModule } from 'primeng/inputnumber';
import { MessageService } from 'primeng/api';
import { HttpErrorResponse } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { Ripple } from 'primeng/ripple';
import { TabsModule } from 'primeng/tabs';

@Component({
  selector: 'app-produtos-form',
  standalone: true,
  imports: [
    CommonModule,
    Checkbox,
    FormsModule,
    ReactiveFormsModule,
    Select,
    ButtonDirective,
    InputTextModule,
    DatePicker,
    InputNumberModule,
    Ripple,
    TabsModule,
  ],
  templateUrl: './produtos-form.html',
  styleUrl: './produtos-form.scss',
})
export class ProdutosForm implements OnInit, OnChanges {
  @Input() ProdutoData: Produto | null = null;
  @Output() saved = new EventEmitter<void>();
  @Output() canceled = new EventEmitter<void>();

  private fb = inject(FormBuilder);
  private messageService = inject(MessageService);
  private produtoService = inject(ProdutoService);
  private estabelecimentoService = inject(EstabelecimentoService);

  tipoProdutoOptions = [
    { label: 'Mercadoria', value: 'MERCADORIA' },
    { label: 'Serviço', value: 'SERVICO' },
  ];

  // Campo "orig" da NF-e (0 a 8): quem cadastra declara, não há padrão.
  origemOptions = [
    { label: '0 - Nacional', value: '0' },
    { label: '1 - Estrangeira (importação direta)', value: '1' },
    { label: '2 - Estrangeira (adquirida no mercado interno)', value: '2' },
    { label: '3 - Nacional (importação entre 40% e 70%)', value: '3' },
    { label: '4 - Nacional (processos produtivos básicos)', value: '4' },
    { label: '5 - Nacional (importação até 40%)', value: '5' },
    { label: '6 - Estrangeira (importação direta, sem similar nacional)', value: '6' },
    { label: '7 - Estrangeira (mercado interno, sem similar nacional)', value: '7' },
    { label: '8 - Nacional (importação superior a 70%)', value: '8' },
  ];

  // Regime do emitente (CRT 1 = Simples Nacional) — decide a obrigatoriedade dos campos fiscais.
  emitenteSimples = signal(false);

  categoriasOptions = signal<any[]>([]);
  fornecedoresOptions = signal<any[]>([]);
  tabelasPrecoOptions = signal<any[]>([]);
  depositosOptions = signal<any[]>([]);
  cClassTribOptions = signal<{ label: string; value: string }[]>([]);

  form!: FormGroup;

  constructor() {
    this.form = this.fb.group({
      id: [this.ProdutoData?.id || null],
      ativo: [this.ProdutoData?.ativo ?? true],
      sku: [this.ProdutoData?.sku || '', [Validators.required, Validators.maxLength(80)]],
      nome: [this.ProdutoData?.nome || '', [Validators.required, Validators.maxLength(200)]],
      tipo: [this.ProdutoData?.tipo || 'MERCADORIA', Validators.required],
      codigoServico: [this.ProdutoData?.codigoServico || ''],
      classTrib: [
        this.ProdutoData?.classTrib || '',
        [Validators.required, Validators.maxLength(10)],
      ],
      cstIbsCbs: [
        this.ProdutoData?.cstIbsCbs || '',
        [Validators.required, Validators.pattern(/^\d{3}$/)],
      ],
      csosn: [this.ProdutoData?.csosn || '', Validators.pattern(/^(\d{3})?$/)],
      codigoTributacaoNacional: [
        this.ProdutoData?.codigoTributacaoNacional || '',
        Validators.pattern(/^(\d{6})?$/),
      ],
      nbs: [this.ProdutoData?.nbs || '', Validators.pattern(/^(\d{9})?$/)],
      categoriaId: [this.ProdutoData?.categoriaId || null],
      unidade: [this.ProdutoData?.unidade || '', [Validators.required, Validators.maxLength(10)]],
      unidadeSecundaria: [this.ProdutoData?.unidadeSecundaria || ''],
      fatorConversao: [this.ProdutoData?.fatorConversao || null],
      codigoExterno: [this.ProdutoData?.codigoExterno || ''],
      descricao: [this.ProdutoData?.descricao || ''],
      ncm: [this.ProdutoData?.ncm || ''],
      ean: [this.ProdutoData?.ean || ''],
      cest: [this.ProdutoData?.cest || ''],
      origem: [this.ProdutoData?.origem || null],

      // Coleções Aninhadas
      precos: this.fb.array([]),
      fornecedores: this.fb.array([]),
      estoqueConfigs: this.fb.array([]),
    });

    // Origem só vale para mercadoria (a NF-e de serviço não tem "orig"); o resto depende do tipo e do regime.
    this.ajustarObrigatoriedade();
    this.form.get('tipo')?.valueChanges.subscribe(() => this.ajustarObrigatoriedade());
  }

  /** Mercadoria de empresa do Simples Nacional: exige CSOSN; classTrib/CST do IBS/CBS ficam opcionais. */
  get exigeCsosn(): boolean {
    return this.emitenteSimples() && this.form.get('tipo')?.value === 'MERCADORIA';
  }

  private ajustarObrigatoriedade(): void {
    const mercadoria = this.form.get('tipo')?.value === 'MERCADORIA';
    const simples = this.exigeCsosn;

    const origem = this.form.get('origem');
    if (mercadoria) {
      origem?.setValidators([Validators.required]);
    } else {
      origem?.clearValidators();
      origem?.setValue(null, { emitEvent: false });
    }
    origem?.updateValueAndValidity({ emitEvent: false });

    this.form
      .get('classTrib')
      ?.setValidators(
        simples ? [Validators.maxLength(10)] : [Validators.required, Validators.maxLength(10)],
      );
    this.form
      .get('cstIbsCbs')
      ?.setValidators(
        simples
          ? [Validators.pattern(/^(\d{3})?$/)]
          : [Validators.required, Validators.pattern(/^\d{3}$/)],
      );
    this.form
      .get('csosn')
      ?.setValidators(
        simples
          ? [Validators.required, Validators.pattern(/^\d{3}$/)]
          : [Validators.pattern(/^(\d{3})?$/)],
      );
    ['classTrib', 'cstIbsCbs', 'csosn'].forEach((campo) =>
      this.form.get(campo)?.updateValueAndValidity({ emitEvent: false }),
    );
  }

  /**
   * Regime do emitente (CRT do estabelecimento próprio). Se a consulta falhar, mantém as regras do
   * regime normal — o backend continua sendo a validação definitiva.
   */
  private carregarRegimeEmitente(): void {
    this.estabelecimentoService.buscarProprio().subscribe({
      next: (proprio) => {
        this.emitenteSimples.set(proprio.crt === 'SIMPLES_NACIONAL');
        this.ajustarObrigatoriedade();
      },
      error: () => {
        // Sem estabelecimento próprio (404) ou serviço fora: segue com as regras do regime normal.
      },
    });
  }

  ngOnInit(): void {
    this.carregarRegimeEmitente();
    this.loadCategorias();
    this.loadFornecedores();
    this.loadTabelasPreco();
    this.loadDepositos();
    this.loadCClassTrib();

    this.populateForm();
  }

  /**
   * A lista só tem códigos de serviço (Anexo VIII); mercadoria segue com texto livre. Se a consulta
   * falhar, a lista fica vazia e o template cai no mesmo campo de texto.
   */
  private loadCClassTrib(): void {
    this.produtoService.getCClassTribServico().subscribe({
      next: (res) =>
        this.cClassTribOptions.set(
          res.map((c) => ({ label: `${c.codigo} - ${c.nome}`, value: c.codigo })),
        ),
      error: () => this.cClassTribOptions.set([]),
    });
  }

  /** Dropdown só para serviço e quando o valor atual existe na lista (senão apareceria em branco). */
  get usarListaCClassTrib(): boolean {
    const atual = this.form.get('classTrib')?.value;
    return (
      this.form.get('tipo')?.value === 'SERVICO' &&
      this.cClassTribOptions().length > 0 &&
      (!atual || this.cClassTribOptions().some((o) => o.value === atual))
    );
  }

  ngOnChanges(changes: SimpleChanges): void {
    // O diálogo de edição abre com os dados parciais da linha da tabela (evita o NG0100 do
    // p-dialog ao abrir de dentro de um subscribe assíncrono); quando o produto completo chega
    // do backend, ProdutoData troca de referência e precisa repopular o form/FormArrays.
    if (changes['ProdutoData'] && !changes['ProdutoData'].firstChange) {
      this.populateForm();
    }
  }

  private populateForm(): void {
    // Limpar os arrays sempre que popular o formulário (útil ao fechar/abrir e ao repopular)
    this.precosFormArray.clear();
    this.fornecedoresFormArray.clear();
    this.estoqueConfigsFormArray.clear();

    if (this.ProdutoData) {
      this.form.patchValue({
        id: this.ProdutoData.id,
        ativo: this.ProdutoData.ativo !== false,
        sku: this.ProdutoData.sku,
        nome: this.ProdutoData.nome,
        tipo: this.ProdutoData.tipo || 'MERCADORIA',
        codigoServico: this.ProdutoData.codigoServico,
        classTrib: this.ProdutoData.classTrib,
        cstIbsCbs: this.ProdutoData.cstIbsCbs,
        csosn: this.ProdutoData.csosn,
        codigoTributacaoNacional: this.ProdutoData.codigoTributacaoNacional,
        nbs: this.ProdutoData.nbs,
        categoriaId: this.ProdutoData.categoriaId,
        unidade: this.ProdutoData.unidade,
        unidadeSecundaria: this.ProdutoData.unidadeSecundaria,
        fatorConversao: this.ProdutoData.fatorConversao,
        codigoExterno: this.ProdutoData.codigoExterno,
        descricao: this.ProdutoData.descricao,
        ncm: this.ProdutoData.ncm,
        ean: this.ProdutoData.ean,
        cest: this.ProdutoData.cest,
        origem: this.ProdutoData.origem,
      });

      // Preencher FormArrays se existirem dados (atenção: dependendo do mapper do Spring e como chega)
      if (this.ProdutoData.precos && Array.isArray(this.ProdutoData.precos)) {
        this.ProdutoData.precos.forEach((p) => this.addPreco(p));
      }
      if (this.ProdutoData.fornecedores && Array.isArray(this.ProdutoData.fornecedores)) {
        this.ProdutoData.fornecedores.forEach((f) => this.addFornecedor(f));
      }
      if (this.ProdutoData.estoqueConfigs && Array.isArray(this.ProdutoData.estoqueConfigs)) {
        this.ProdutoData.estoqueConfigs.forEach((e) => this.addEstoqueConfig(e));
      }
    }
  }

  // --- Loads para os Selects ---
  loadCategorias() {
    this.produtoService.getCategoriasDropdown().subscribe({
      next: (res) => {
        const content = res._embedded
          ? res._embedded.produtoCategoriaResponseDTOList || res._embedded.produto_categoria || []
          : res.content || [];
        this.categoriasOptions.set(content.map((c: any) => ({ label: c.nome, value: c.id })));
      },
    });
  }

  loadFornecedores() {
    this.produtoService.getFornecedoresDropdown().subscribe({
      next: (res) => {
        const content = res._embedded
          ? res._embedded.fornecedorResponseDTOList || res._embedded.fornecedor || []
          : res.content || [];
        this.fornecedoresOptions.set(
          content.map((f: any) => ({ label: f.pessoaNomeRazao || f.id, value: f.id })),
        );
      },
    });
  }

  loadTabelasPreco() {
    this.produtoService.getTabelasPrecoDropdown().subscribe({
      next: (res) => {
        const content = res._embedded
          ? res._embedded.tabelaPrecoResponseDTOList || res._embedded.tabela_preco || []
          : res.content || [];
        this.tabelasPrecoOptions.set(content.map((t: any) => ({ label: t.nome, value: t.id })));
      },
    });
  }

  loadDepositos() {
    this.produtoService.getDepositosDropdown().subscribe({
      next: (res) => {
        const content = res.content || []; // Dependendo do HATEOAS: res._embedded?.depositos || res.content
        this.depositosOptions.set(content.map((d: any) => ({ label: d.nome, value: d.id })));
      },
    });
  }

  // --- Gestão dos FormArrays ---
  get precosFormArray() {
    return this.form.get('precos') as FormArray;
  }
  get fornecedoresFormArray() {
    return this.form.get('fornecedores') as FormArray;
  }
  get estoqueConfigsFormArray() {
    return this.form.get('estoqueConfigs') as FormArray;
  }

  addPreco(precoData?: ProdutoPrecoDTO) {
    this.precosFormArray.push(
      this.fb.group({
        id: [precoData?.id || null],
        tabelaPrecoId: [precoData?.tabelaPrecoId || null, Validators.required],
        preco: [precoData?.preco || null, Validators.required],
        inicioVigencia: [
          precoData?.inicioVigencia ? new Date(precoData.inicioVigencia) : null,
          Validators.required,
        ],
        fimVigencia: [precoData?.fimVigencia ? new Date(precoData.fimVigencia) : null],
      }),
    );
  }

  removePreco(index: number) {
    this.precosFormArray.removeAt(index);
  }

  addFornecedor(fornecedorData?: ProdutoFornecedorDTO) {
    this.fornecedoresFormArray.push(
      this.fb.group({
        id: [fornecedorData?.id || null],
        fornecedorId: [fornecedorData?.fornecedorId || null, Validators.required],
        codigoProdutoFornecedor: [fornecedorData?.codigoProdutoFornecedor || ''],
        precoCusto: [fornecedorData?.precoCusto || null],
        leadTimeDias: [fornecedorData?.leadTimeDias || null],
        preferencial: [fornecedorData?.preferencial ?? false],
        ativo: [fornecedorData?.ativo ?? true],
      }),
    );
  }

  removeFornecedor(index: number) {
    this.fornecedoresFormArray.removeAt(index);
  }

  addEstoqueConfig(estoqueData?: ProdutoEstoqueConfigDTO) {
    this.estoqueConfigsFormArray.push(
      this.fb.group({
        id: [estoqueData?.id || null],
        fornecedorPreferencialId: [estoqueData?.fornecedorPreferencialId || null],
        depositoId: [estoqueData?.depositoId || null, Validators.required],
        estoqueMinimo: [estoqueData?.estoqueMinimo || null],
        estoqueMaximo: [estoqueData?.estoqueMaximo || null],
        pontoReposicao: [estoqueData?.pontoReposicao || null],
        leadTimeDias: [estoqueData?.leadTimeDias || null],
      }),
    );
  }

  removeEstoqueConfig(index: number) {
    this.estoqueConfigsFormArray.removeAt(index);
  }

  // --- Salvar ---
  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const produtoData = this.form.value;

    // Ajustar datas para formato YYYY-MM-DD
    if (produtoData.precos) {
      produtoData.precos = produtoData.precos.map((p: any) => ({
        ...p,
        inicioVigencia: p.inicioVigencia
          ? new Date(p.inicioVigencia).toISOString().split('T')[0]
          : null,
        fimVigencia: p.fimVigencia ? new Date(p.fimVigencia).toISOString().split('T')[0] : null,
      }));
    }

    if (this.ProdutoData?.id) {
      this.produtoService.update(this.ProdutoData.id, produtoData).subscribe({
        next: () => {
          this.saved.emit();
          this.messageService.add({
            severity: 'success',
            summary: 'Sucesso',
            detail: 'Produto atualizado.',
          });
        },
        error: (err: HttpErrorResponse) =>
          this.messageService.add({
            severity: 'error',
            summary: 'Erro',
            detail: err.error?.message || 'Erro ao atualizar produto!',
          }),
      });
    } else {
      this.produtoService.create(produtoData).subscribe({
        next: () => {
          this.saved.emit();
          this.messageService.add({
            severity: 'success',
            summary: 'Sucesso',
            detail: 'Produto criado.',
          });
        },
        error: (err: HttpErrorResponse) =>
          this.messageService.add({
            severity: 'error',
            summary: 'Erro',
            detail: err.error?.message || 'Erro ao criar produto!',
          }),
      });
    }
  }

  onCancel(): void {
    this.canceled.emit();
  }
}
