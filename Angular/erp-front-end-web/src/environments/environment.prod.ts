export const environment = {
  production: true,
  // Mesma origem do portal: o nginx expõe o gateway em /gw/ (sem CORS, sem IP/domínio no build).
  apiUrl: '/gw',
};
