import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MenuItem, MessageService } from 'primeng/api';
import { TenantLoginService } from '../../pages/login/service/tenant-login.service';
import { ToastrService } from 'ngx-toastr';
import { Toast } from 'primeng/toast';
import { NgOptimizedImage } from '@angular/common';
import { ThemeService } from '../../util/theme.service';
import { CHANGELOG } from '../../pages/novidades/changelog';

@Component({
  selector: 'app-web-layout',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Toast, NgOptimizedImage],
  templateUrl: './web-layout.html',
  styleUrl: './web-layout.scss',
})
export class WebLayout {
  ultimaNovidade = CHANGELOG[0];
  isCollapsed = true;
  isDropdownOpen = false;
  isMobile = false;
  userEmail = sessionStorage.getItem('username') || 'dummy@gmail.com';
  logoutError = '';

  user = {
    name: this.userEmail,
    role: 'Admin',
  };

  menuItems: MenuItem[] = [
    { label: 'Overview', icon: 'pi pi-home', routerLink: '/web/home' },
    { label: 'Assinar Plano', icon: 'pi pi-credit-card', routerLink: '/web/assinar' },
    {
      label: 'Parceiros de Negócio',
      icon: 'pi pi-users',
      path: '/web/cadastros/parceiros',
      items: [
        { label: 'Pessoas (Geral)', icon: 'pi pi-user', routerLink: '/web/cadastros/pessoas' },
        { label: 'Clientes', icon: 'pi pi-shopping-bag', routerLink: '/web/cadastros/clientes' },
        { label: 'Fornecedores', icon: 'pi pi-truck', routerLink: '/web/cadastros/fornecedores' },
        { label: 'Vendedores', icon: 'pi pi-briefcase', routerLink: '/web/cadastros/vendedores' },
        {
          label: 'Transportadoras',
          icon: 'pi pi-map',
          routerLink: '/web/cadastros/transportadoras',
        },
        { label: 'Grupo de Clientes', icon: 'pi pi-sitemap', routerLink: '/web/cadastros/grp_c' },
      ],
    },
    {
      label: 'Estoque & Produtos',
      icon: 'pi pi-box',
      path: '/web/cadastros/produtos',
      items: [
        { label: 'Produtos', icon: 'pi pi-tags', routerLink: '/web/cadastros/produtos' },
        { label: 'Categorias', icon: 'pi pi-bookmark', routerLink: '/web/cadastros/categorias' },
        { label: 'Depósitos', icon: 'pi pi-building', routerLink: '/web/cadastros/depositos' },
        { label: 'Saldos de Estoque', icon: 'pi pi-warehouse', routerLink: '/web/estoque/saldos' },
        {
          label: 'Movimentos de Estoque',
          icon: 'pi pi-arrow-right-arrow-left',
          routerLink: '/web/estoque/movimentos',
        },
        {
          label: 'Pendências de Estoque',
          icon: 'pi pi-exclamation-triangle',
          routerLink: '/web/estoque/pendencias',
        },
        {
          label: 'Tabelas de Preço',
          icon: 'pi pi-dollar',
          routerLink: '/web/cadastros/tabela-preco',
        },
        {
          label: 'Preços por Grupo',
          icon: 'pi pi-users',
          routerLink: '/web/cadastros/tabela-preco-grupo',
        },
      ],
    },
    {
      label: 'Produção',
      icon: 'pi pi-cog',
      path: '/web/producao/ordens',
      items: [
        {
          label: 'Fichas Técnicas',
          icon: 'pi pi-file',
          routerLink: '/web/producao/fichas-tecnicas',
        },
        { label: 'Ordens de Produção', icon: 'pi pi-cog', routerLink: '/web/producao/ordens' },
      ],
    },
    {
      label: 'Compras',
      icon: 'pi pi-cart-plus',
      path: '/web/compras/requisicoes',
      items: [
        { label: 'Requisições', icon: 'pi pi-file-edit', routerLink: '/web/compras/requisicoes' },
        { label: 'Cotações', icon: 'pi pi-percentage', routerLink: '/web/compras/cotacoes' },
        { label: 'Pedidos', icon: 'pi pi-shopping-cart', routerLink: '/web/compras/pedidos' },
      ],
    },
    {
      label: 'Comercial & Financeiro',
      icon: 'pi pi-wallet',
      path: '/web/financeiro',
      items: [
        {
          label: 'Condições de Pagamento',
          icon: 'pi pi-id-card',
          routerLink: '/web/cadastros/cond-pagamento',
        },
        // A tabela de "condicao_pagamento_parcela" é gerenciada DENTRO da tela de Condição de Pagamento.
      ],
    },
    {
      label: 'Contas a Pagar',
      icon: 'pi pi-arrow-left',
      path: '/web/financeiro/pagaveis',
      items: [
        {
          label: 'Títulos a Pagar',
          icon: 'pi pi-file',
          routerLink: '/web/financeiro/pagaveis',
          disabled: true,
        },
        {
          label: 'Pagamentos / Baixas',
          icon: 'pi pi-money-bill',
          routerLink: '/web/financeiro/pagaveis/baixas',
          disabled: true,
        },
        {
          label: 'Adiantamentos a Fornecedores',
          icon: 'pi pi-arrow-up-right',
          routerLink: '/web/financeiro/pagaveis/adiantamentos',
          disabled: true,
        },
        {
          label: 'Empréstimos / Financiamentos',
          icon: 'pi pi-percentage',
          routerLink: '/web/financeiro/emprestimos',
          disabled: true,
        },
      ],
    },
    {
      label: 'Contas a Receber',
      icon: 'pi pi-arrow-right',
      path: '/web/financeiro/recebiveis',
      items: [
        {
          label: 'Pedidos de Venda',
          icon: 'pi pi-shopping-cart',
          routerLink: '/web/vendas/pedidos',
        },
        {
          label: 'Títulos a Receber',
          icon: 'pi pi-file',
          routerLink: '/web/financeiro/recebiveis',
          disabled: true,
        },
        {
          label: 'Recebimentos / Baixas',
          icon: 'pi pi-wallet',
          routerLink: '/web/financeiro/recebiveis/baixas',
          disabled: true,
        },
        {
          label: 'Cobrança',
          icon: 'pi pi-megaphone',
          routerLink: '/web/financeiro/recebiveis/cobranca',
          disabled: true,
        },
        {
          label: 'Adiantamentos de Clientes',
          icon: 'pi pi-arrow-down-left',
          routerLink: '/web/financeiro/recebiveis/adiantamentos',
          disabled: true,
        },
        {
          label: 'Antecipação / Desconto',
          icon: 'pi pi-bolt',
          routerLink: '/web/financeiro/recebiveis/antecipacao',
          disabled: true,
        },
      ],
    },
    {
      label: 'Compensações',
      icon: 'pi pi-arrow-right-arrow-left',
      /*routerLink: '/web/financeiro/compensacoes',*/
      disabled: true,
    },

    {
      label: 'Segurança',
      icon: 'pi pi-server',
      path: '/web/security',
      items: [
        { label: 'Usuários', icon: 'pi pi-user', routerLink: '/web/security/users' },
        { label: 'Roles', icon: 'pi pi-id-card', routerLink: '/web/security/roles' },
        {
          label: 'Configurar Roles',
          icon: 'pi pi-sitemap',
          routerLink: '/web/security/role-permissions',
        },
        { label: 'Atribuir Acessos', icon: 'pi pi-key', routerLink: '/web/security/user-roles' },
      ],
    },
    {
      label: 'Dados & Migração',
      icon: 'pi pi-database',
      path: '/web/dados',
      items: [
        {
          label: 'Exportar Dados',
          icon: 'pi pi-download',
          routerLink: '/web/dados/exportar',
          permissao: 'MIGRACAO_EXPORTAR',
        },
        {
          label: 'Importar Dados',
          icon: 'pi pi-upload',
          routerLink: '/web/dados/importar',
          permissao: 'MIGRACAO_IMPORTAR',
        },
      ],
    },
    {
      label: 'Subscrições',
      icon: 'pi pi-barcode',
      path: '/web/subscriptions',
      items: [
        { label: 'Planos', icon: 'pi pi-book', routerLink: '/web/cadastros/plans', disabled: true },
        {
          label: 'Assinaturas',
          icon: 'pi pi-wallet',
          routerLink: '/web/cadastros/subscription',
          disabled: true,
        },
        {
          label: 'Pagamentos',
          icon: 'pi pi-receipt',
          routerLink: '/web/cadastros/invoices',
          disabled: true,
        },
      ],
    },
    {
      label: 'Configurações',
      icon: 'pi pi-cog',
      path: '/web/config',
      items: [
        {
          label: 'Emissão Fiscal',
          icon: 'pi pi-shield',
          routerLink: '/web/config/emissao-fiscal',
        },
      ],
    },
    { label: 'Relatórios', icon: 'pi pi-chart-bar' /*routerLink: '/web/relatorios'*/ },
  ];

  settingsItem: MenuItem = { label: 'Configurações', icon: 'pi pi-cog', routerLink: '/web/config' };

  /*userMenuItems: MenuItem[] = [
    { label: 'Sair', icon: 'pi pi-sign-out', command: () => this.logout() }
  ];*/

  constructor(
    private router: Router,
    private logoutService: TenantLoginService,
    private messageService: MessageService,
    private toastService: ToastrService,
    protected themeService: ThemeService,
  ) {
    this.filtrarMenuPorPermissao();
    this.checkScreenSize();
    window.addEventListener('resize', () => {
      this.checkScreenSize();
    });
  }

  /** Esconde (não desabilita) subitens com `permissao` que o usuário não tem; grupo que fica vazio some. */
  private filtrarMenuPorPermissao() {
    const authorities = this.logoutService.getAuthorities();
    this.menuItems = this.menuItems
      .map((item) => {
        if (!item.items?.some((s) => s['permissao'])) return item;
        return {
          ...item,
          items: item.items.filter((s) => !s['permissao'] || authorities.includes(s['permissao'])),
        };
      })
      .filter((item) => !item.items || item.items.length > 0);
  }

  checkScreenSize() {
    this.isMobile = window.innerWidth < 1024;

    this.isCollapsed = this.isMobile;
  }

  toggleSidebar() {
    this.isCollapsed = !this.isCollapsed;
  }

  toggleDropdown() {
    this.isDropdownOpen = !this.isDropdownOpen;
  }

  toggleSubmenu(item: any) {
    if (item.items) {
      item.expanded = !item.expanded;
    }
  }

  logout() {
    this.logoutError = '';
    this.logoutService.logout().subscribe({
      next: () => {
        this.messageService.add({
          severity: 'success',
          summary: 'Sucesso',
          detail: 'Logout realizado com sucesso!',
        });
        this.isDropdownOpen = false;
        sessionStorage.clear();
        /*sessionStorage.removeItem('auth-token');
        sessionStorage.removeItem('username');
        sessionStorage.removeItem('refresh-token');*/
        this.router.navigate(['/login']);
      },
      error: () => {
        this.logoutError = 'Erro ao sair. Tente novamente.';
        this.messageService.add({
          severity: 'error',
          summary: 'Erro',
          detail: 'Erro ao realizar logout!',
        });
      },
    });
  }
}
