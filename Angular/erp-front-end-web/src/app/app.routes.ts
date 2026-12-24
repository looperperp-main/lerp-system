import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './util/auth.guard';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/landing/landing').then((m) => m.Landing),
    canActivate: [guestGuard],
  },
  { path: 'login', loadComponent: () => import('./pages/login/login').then((m) => m.TenantLogin) },
  {
    path: 'ativar',
    loadComponent: () => import('./pages/ativar/ativar').then((m) => m.AtivarConta),
  },
  {
    path: 'cadastrar-parceiro',
    loadComponent: () =>
      import('./pages/parceiro/parceiro-cadastro').then((m) => m.ParceiroCadastro),
  },
  {
    path: 'criar-conta',
    loadComponent: () => import('./pages/criar-conta/criar-conta').then((m) => m.CriarConta),
  },
  {
    path: 'esqueci-senha',
    loadComponent: () => import('./pages/esqueci-senha/esqueci-senha').then((m) => m.EsqueciSenha),
  },
  {
    path: 'redefinir-senha',
    loadComponent: () =>
      import('./pages/esqueci-senha/redefinir-senha').then((m) => m.RedefinirSenha),
  },
  {
    path: 'web',
    loadComponent: () => import('./components/web-layout/web-layout').then((m) => m.WebLayout),
    canActivate: [authGuard],
    children: [
      { path: '', redirectTo: 'home', pathMatch: 'full' },
      {
        path: 'home',
        loadComponent: () => import('./pages/home/home').then((m) => m.Home),
        data: { breadcrumb: [{ label: 'Overview' }] },
      },
      {
        path: 'novidades',
        loadComponent: () => import('./pages/novidades/novidades').then((m) => m.Novidades),
        data: {
          breadcrumb: [{ label: 'Home', link: '/web/home' }, { label: 'Novidades' }],
        },
      },
      {
        path: 'minha-conta',
        loadComponent: () => import('./pages/minha-conta/minha-conta').then((m) => m.MinhaConta),
        data: {
          breadcrumb: [{ label: 'Home', link: '/web/home' }, { label: 'Minha Conta' }],
        },
      },
      {
        path: 'assinar',
        loadComponent: () => import('./pages/assinar/assinar').then((m) => m.Assinar),
        data: {
          breadcrumb: [{ label: 'Home', link: '/web/home' }, { label: 'Assinar Plano' }],
        },
      },
      {
        path: 'cadastros/grp_c',
        loadComponent: () =>
          import('./pages/cadastros/grupo-clientes/grupo-clientes').then((m) => m.GrupoClientes),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Grupo de Clientes' },
          ],
        },
      },
      {
        path: 'cadastros/depositos',
        loadComponent: () =>
          import('./pages/cadastros/deposito/depositos').then((m) => m.Depositos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Depósitos' },
          ],
        },
      },
      {
        path: 'estoque/saldos',
        loadComponent: () => import('./pages/estoque/saldos/saldos').then((m) => m.Saldos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Saldos de Estoque' },
          ],
        },
      },
      {
        path: 'estoque/movimentos',
        loadComponent: () =>
          import('./pages/estoque/movimentos/movimentos').then((m) => m.Movimentos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Movimentos de Estoque' },
          ],
        },
      },
      {
        path: 'dados/exportar',
        loadComponent: () => import('./pages/dados/exportar/exportar').then((m) => m.Exportar),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Dados & Migração' },
            { label: 'Exportar Dados' },
          ],
        },
      },
      {
        path: 'dados/importar',
        loadComponent: () => import('./pages/dados/importar/importar').then((m) => m.Importar),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Dados & Migração' },
            { label: 'Importar Dados' },
          ],
        },
      },
      {
        path: 'estoque/pendencias',
        loadComponent: () =>
          import('./pages/estoque/pendencias/pendencias').then((m) => m.Pendencias),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Pendências de Estoque' },
          ],
        },
      },
      {
        path: 'producao/fichas-tecnicas',
        loadComponent: () =>
          import('./pages/producao/fichas-tecnicas/fichas-tecnicas').then((m) => m.FichasTecnicas),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Produção' },
            { label: 'Fichas Técnicas' },
          ],
        },
      },
      {
        path: 'producao/ordens',
        loadComponent: () => import('./pages/producao/ordens/ordens').then((m) => m.Ordens),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Produção' },
            { label: 'Ordens de Produção' },
          ],
        },
      },
      {
        path: 'cadastros/cond-pagamento',
        loadComponent: () =>
          import('./pages/cadastros/cond-pagamento/cond-pagamentos').then((m) => m.CondPagamentos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Comercial & Financeiro' },
            { label: 'Condições de Pagamento' },
          ],
        },
      },
      {
        path: 'compras/requisicoes',
        loadComponent: () =>
          import('./pages/compras/requisicoes/requisicoes').then((m) => m.Requisicoes),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Compras' },
            { label: 'Requisições' },
          ],
        },
      },
      {
        path: 'compras/pedidos',
        loadComponent: () => import('./pages/compras/pedidos/pedidos').then((m) => m.Pedidos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Compras' },
            { label: 'Pedidos de Compra' },
          ],
        },
      },
      {
        path: 'compras/pedidos/:id',
        loadComponent: () =>
          import('./pages/compras/pedidos/pedido-detalhe/pedido-detalhe').then(
            (m) => m.PedidoDetalhe,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Compras' },
            { label: 'Pedidos de Compra', link: '/web/compras/pedidos' },
            { label: 'Detalhe do Pedido' },
          ],
        },
      },
      {
        path: 'compras/cotacoes',
        loadComponent: () => import('./pages/compras/cotacoes/cotacoes').then((m) => m.Cotacoes),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Compras' },
            { label: 'Cotações' },
          ],
        },
      },
      {
        path: 'compras/cotacoes/:id',
        loadComponent: () =>
          import('./pages/compras/cotacoes/cotacao-detalhe/cotacao-detalhe').then(
            (m) => m.CotacaoDetalhe,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Compras' },
            { label: 'Cotações', link: '/web/compras/cotacoes' },
            { label: 'Detalhe da Cotação' },
          ],
        },
      },
      {
        path: 'vendas/pedidos',
        loadComponent: () => import('./pages/vendas/pedidos/pedidos').then((m) => m.Pedidos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Comercial & Financeiro' },
            { label: 'Pedidos de Venda' },
          ],
        },
      },
      {
        path: 'vendas/pedidos/:id',
        loadComponent: () =>
          import('./pages/vendas/pedidos/pedido-detalhe/pedido-detalhe').then(
            (m) => m.PedidoDetalhe,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Comercial & Financeiro' },
            { label: 'Pedidos de Venda', link: '/web/vendas/pedidos' },
            { label: 'Detalhe do Pedido' },
          ],
        },
      },
      {
        path: 'cadastros/pessoas',
        loadComponent: () => import('./pages/cadastros/pessoas/pessoas').then((m) => m.Pessoas),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Pessoas (Geral)' },
          ],
        },
      },
      {
        path: 'cadastros/pessoas/:pessoaId/estabelecimentos',
        loadComponent: () =>
          import('./pages/cadastros/estabelecimento/estabelecimentos').then(
            (m) => m.Estabelecimentos,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Pessoas (Geral)', link: '/web/cadastros/pessoas' },
            { label: 'Filiais' },
          ],
        },
      },
      {
        path: 'cadastros/pessoas/:pessoaId/estabelecimentos/:estabelecimentoId/emissao-fiscal',
        loadComponent: () =>
          import('./pages/cadastros/estabelecimento/emissao-fiscal/emissao-fiscal').then(
            (m) => m.EmissaoFiscalConfig,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Pessoas (Geral)', link: '/web/cadastros/pessoas' },
            { label: 'Filiais' },
            { label: 'Emissão Fiscal' },
          ],
        },
      },
      {
        path: 'cadastros/vendedores',
        loadComponent: () =>
          import('./pages/cadastros/vendedores/vendedores').then((m) => m.Vendedores),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Vendedores' },
          ],
        },
      },
      {
        path: 'cadastros/clientes',
        loadComponent: () => import('./pages/cadastros/cliente/clientes').then((m) => m.Clientes),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Clientes' },
          ],
        },
      },
      {
        path: 'cadastros/categorias',
        loadComponent: () =>
          import('./pages/cadastros/produto-categoria/produto-categoria').then(
            (m) => m.ProdutoCategoria,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Categorias' },
          ],
        },
      },
      {
        path: 'cadastros/fornecedores',
        loadComponent: () =>
          import('./pages/cadastros/fornecedores/fornecedores').then((m) => m.Fornecedores),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Fornecedores' },
          ],
        },
      },
      {
        path: 'cadastros/transportadoras',
        loadComponent: () =>
          import('./pages/cadastros/transportadoras/transportadoras').then(
            (m) => m.Transportadoras,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Parceiros de Negócio' },
            { label: 'Transportadoras' },
          ],
        },
      },
      {
        path: 'cadastros/tabela-preco',
        loadComponent: () =>
          import('./pages/cadastros/tabela-precos/tabela-precos').then((m) => m.TabelaPrecos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Tabelas de Preço' },
          ],
        },
      },
      {
        path: 'cadastros/tabela-preco-grupo',
        loadComponent: () =>
          import('./pages/cadastros/grupo-cliente-tabela-preco/grupo-cliente-tabela-preco').then(
            (m) => m.GrupoClienteTabelaPrecoComponent,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Preços por Grupo' },
          ],
        },
      },
      {
        path: 'cadastros/produtos',
        loadComponent: () => import('./pages/cadastros/produtos/produtos').then((m) => m.Produtos),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Estoque & Produtos' },
            { label: 'Produtos' },
          ],
        },
      },
      {
        path: 'security/users',
        loadComponent: () => import('./pages/security/users/users').then((m) => m.SecurityUsers),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Segurança' },
            { label: 'Usuários' },
          ],
        },
      },
      {
        path: 'security/roles',
        loadComponent: () => import('./pages/security/roles/roles').then((m) => m.SecurityRoles),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Segurança' },
            { label: 'Roles' },
          ],
        },
      },
      {
        path: 'security/role-permissions',
        loadComponent: () =>
          import('./pages/security/role-permissions/role-permissions').then(
            (m) => m.SecurityRolePermissions,
          ),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Segurança' },
            { label: 'Configurar Roles' },
          ],
        },
      },
      {
        path: 'config/emissao-fiscal',
        loadComponent: () =>
          import('./pages/config/emissao-fiscal-redirect').then((m) => m.EmissaoFiscalRedirect),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Configurações' },
            { label: 'Emissão Fiscal' },
          ],
        },
      },
      {
        path: 'security/user-roles',
        loadComponent: () =>
          import('./pages/security/user-roles/user-roles').then((m) => m.SecurityUserRoles),
        data: {
          breadcrumb: [
            { label: 'Home', link: '/web/home' },
            { label: 'Segurança' },
            { label: 'Atribuir Acessos' },
          ],
        },
      },
    ],
  },
  { path: '**', redirectTo: 'login' },
];
