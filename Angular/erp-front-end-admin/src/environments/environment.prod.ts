export const environment = {
  production: true,
  // O admin só é servido pelo nginx em 127.0.0.1:4201 (túnel SSH); /gw/ aponta pro gateway.
  apiUrl: '/gw',
};
