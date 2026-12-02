# API de PixelVault – Versión 1

Base: `http://localhost:8080`. Formato JSON. Salvo `/api/auth/**`, todas las rutas exigen `Authorization: Bearer <token>`.
Errores comunes a todas las rutas protegidas: `401` (sin token / token no válido o caducado) y, en `/api/admin/**`, `403` (rol CLIENTE).
Formato de error: `{ fecha, status, error, mensaje, ruta }`.

Rol: **Auth** = público, **Cliente** = cualquier usuario autenticado, **Admin** = solo ADMIN.

## Autenticación (Shin)

| Método | Ruta | Rol | DTO entrada | DTO salida | Respuestas |
|---|---|---|---|---|---|
| POST | `/api/auth/registro` | Público | `RegistroDto` | `TokenDto` | 201, 400, 409 |
| POST | `/api/auth/login` | Público | `LoginDto` | `TokenDto` | 200, 400, 401 |

## Usuarios (Josemi)

| Método | Ruta | Rol | Entrada | Salida | Respuestas |
|---|---|---|---|---|---|
| GET | `/api/usuarios/me` | Cliente | – | `UsuarioDto` | 200, 401 |
| PUT | `/api/usuarios/me` | Cliente | `UsuarioActualizarDto` | `UsuarioDto` | 200, 400, 401 |
| GET | `/api/admin/usuarios` | Admin | – | `List<UsuarioDto>` | 200, 401, 403 |
| PUT | `/api/admin/usuarios/{id}/rol` | Admin | `CambioRolDto` | `UsuarioDto` | 200, 400, 404, 401, 403 |

## Categorías (Shin)

| Método | Ruta | Rol | Entrada | Salida | Respuestas |
|---|---|---|---|---|---|
| GET | `/api/categorias` | Cliente | – | `List<GeneroDto>` | 200 |
| GET | `/api/categorias/{id}` | Cliente | – | `GeneroDto` | 200, 404 |
| GET | `/api/categorias/{id}/productos` | Cliente | – | `List<VideojuegoResumenDto>` | 200, 404 |
| GET | `/api/admin/categorias` | Admin | – | `List<GeneroDto>` | 200 |
| POST | `/api/admin/categorias` | Admin | `GeneroCrearDto` | `GeneroDto` | 201, 400, 409 |
| PUT | `/api/admin/categorias/{id}` | Admin | `GeneroCrearDto` | `GeneroDto` | 200, 400, 404, 409 |
| DELETE | `/api/admin/categorias/{id}` | Admin | – | – | 204, 404, 409 (tiene productos) |

## Productos (Josemi)

Parámetros de `GET /api/productos` (opcionales y combinables): `categoriaId`, `q`, `precioMin`, `precioMax`, `soloDisponibles`, `orden` (NOMBRE, PRECIO, NOVEDAD), `direccion` (ASC, DESC), `plataforma` (PC, PS5, XBOX, SWITCH). Si `precioMin > precioMax` → 400. Filtrado: Persona A (`BusquedaService`); ordenación: Persona B.

| Método | Ruta | Rol | Entrada | Salida | Respuestas |
|---|---|---|---|---|---|
| GET | `/api/productos` | Cliente | query (ver arriba) | `List<VideojuegoResumenDto>` | 200, 400 |
| GET | `/api/productos/destacados` | Cliente | – | `List<VideojuegoResumenDto>` | 200 |
| GET | `/api/productos/sku/{sku}` | Cliente | – | `VideojuegoDetalleDto` | 200, 404 |
| GET | `/api/productos/{id}` | Cliente | – | `VideojuegoDetalleDto` | 200, 404 (inexistente o retirado) |
| GET | `/api/admin/productos` | Admin | – | `List<VideojuegoDetalleDto>` | 200 |
| GET | `/api/admin/productos/stock-bajo?umbral=5` | Admin | – | `List<VideojuegoDetalleDto>` | 200, 400 |
| POST | `/api/admin/productos` | Admin | `VideojuegoCrearDto` | `VideojuegoDetalleDto` | 201, 400, 409 |
| PUT | `/api/admin/productos/{id}` | Admin | `VideojuegoCrearDto` | `VideojuegoDetalleDto` | 200, 400, 404, 409 |
| DELETE | `/api/admin/productos/{id}` | Admin | – | – | 204, 404 (lo marca retirado) |
| PUT | `/api/admin/productos/{id}/stock` | Admin | `StockDto` | `VideojuegoDetalleDto` | 200, 400, 404, 409 (stock negativo) |
| PUT | `/api/admin/productos/{id}/reactivar` | Admin | – | `VideojuegoDetalleDto` | 200, 404 |

## Carrito (Shin)

| Método | Ruta | Rol | Entrada | Salida | Respuestas |
|---|---|---|---|---|---|
| GET | `/api/carrito` | Cliente | – | `CarritoDto` | 200 |
| POST | `/api/carrito/lineas` | Cliente | `AnadirLineaDto` | `CarritoDto` | 201, 400, 404, 409 |
| PUT | `/api/carrito/lineas/{productoId}` | Cliente | `CantidadDto` | `CarritoDto` | 200, 400, 404, 409 |
| DELETE | `/api/carrito/lineas/{productoId}` | Cliente | – | `CarritoDto` | 200, 404 |
| DELETE | `/api/carrito` | Cliente | – | `CarritoDto` | 200 |

`CarritoDto`: `lineas`, `numeroArticulos`, `subtotal`, `gastosEnvio`, `total`, `faltaParaEnvioGratis`, `avisos`, `confirmable`.
Envío: `tienda.envio.coste` (4,99 €) salvo subtotal ≥ `tienda.envio.gratis-desde` (50 €) o carrito vacío.

## Pedidos (Josemi)

| Método | Ruta | Rol | Entrada | Salida | Respuestas |
|---|---|---|---|---|---|
| POST | `/api/pedidos` | Cliente | `ConfirmarPedidoDto` (opcional) | `PedidoDetalleDto` | 201, 400 (sin dirección), 409 (vacío / sin stock) |
| GET | `/api/pedidos?estado=` | Cliente | – | `List<PedidoResumenDto>` | 200, 400 |
| GET | `/api/pedidos/{id}` | Cliente | – | `PedidoDetalleDto` | 200, 404 (inexistente o de otro) |
| PUT | `/api/pedidos/{id}/cancelar` | Cliente | – | `PedidoDetalleDto` | 200, 404, 409 |
| GET | `/api/admin/pedidos?estado=&desde=&hasta=&email=` | Admin | – | `List<PedidoResumenDto>` | 200, 400 |
| GET | `/api/admin/pedidos/{id}` | Admin | – | `PedidoDetalleDto` | 200, 404 |
| PUT | `/api/admin/pedidos/{id}/estado` | Admin | `CambioEstadoDto` | `PedidoDetalleDto` | 200, 400, 404, 409 (transición no válida) |

Transiciones: PENDIENTE→PAGADO/CANCELADO · PAGADO→ENVIADO/CANCELADO · ENVIADO→ENTREGADO · ENTREGADO y CANCELADO, finales. Al cancelar se repone el stock.
