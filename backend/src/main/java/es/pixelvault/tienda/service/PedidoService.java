package es.pixelvault.tienda.service;

import es.pixelvault.tienda.dto.CambioEstadoDto;
import es.pixelvault.tienda.dto.ConfirmarPedidoDto;
import es.pixelvault.tienda.dto.LineaPedidoDto;
import es.pixelvault.tienda.dto.PedidoDetalleDto;
import es.pixelvault.tienda.dto.PedidoResumenDto;
import es.pixelvault.tienda.exception.ConflictoException;
import es.pixelvault.tienda.exception.PeticionInvalidaException;
import es.pixelvault.tienda.exception.RecursoNoEncontradoException;
import es.pixelvault.tienda.model.Carrito;
import es.pixelvault.tienda.model.EstadoPedido;
import es.pixelvault.tienda.model.LineaCarrito;
import es.pixelvault.tienda.model.LineaPedido;
import es.pixelvault.tienda.model.Pedido;
import es.pixelvault.tienda.model.Usuario;
import es.pixelvault.tienda.model.Videojuego;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/*
 * Pedidos y su ciclo de vida. Depende de CarritoService y EnvioService (Persona A)
 * y de VideojuegoService para el stock.
 * <p>
 * Los métodos que modifican stock o estado son synchronized: la comprobación de stock y el
 * descuento forman una unidad (si algo falla, no se modifica nada).
 */
@Service
public class PedidoService {

    private final CarritoService carritoService;
    private final UsuarioActualService usuarioActualService;
    private final EnvioService envioService;
    private final VideojuegoService videojuegoService;

    private final Map<Long, Pedido> pedidos = new ConcurrentHashMap<>();
    private final AtomicLong secuencia = new AtomicLong(0);

    public PedidoService(CarritoService carritoService,
                         UsuarioActualService usuarioActualService,
                         EnvioService envioService,
                         VideojuegoService videojuegoService) {
        this.carritoService = carritoService;
        this.usuarioActualService = usuarioActualService;
        this.envioService = envioService;
        this.videojuegoService = videojuegoService;
    }

    // ---------------------------------------------------------------- cliente

    /*
     * Confirma el carrito del usuario autenticado:
     * 1) carrito no vacío y todas las líneas con stock (si no, 409 y no se toca nada),
     * 2) crea el pedido PENDIENTE con copia de nombres y precios,
     * 3) descuenta el stock y 4) vacía el carrito.
     */
    public synchronized PedidoDetalleDto confirmar(ConfirmarPedidoDto dto) {
        Usuario usuario = usuarioActualService.obtenerUsuario();
        Carrito carrito = carritoService.obtenerEntidad(usuario);

        if (carrito.getLineas().isEmpty()) {
            throw new ConflictoException("No puedes confirmar un pedido con el carrito vacío");
        }
        List<String> problemas = carritoService.detectarProblemas(carrito);
        if (!problemas.isEmpty()) {
            throw new ConflictoException("No se puede confirmar el pedido: " + String.join("; ", problemas));
        }
        String direccion = elegirDireccion(dto, usuario);

        Pedido pedido = new Pedido();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (LineaCarrito lc : carrito.getLineas()) {
            Videojuego v = lc.getVideojuego();
            LineaPedido lp = new LineaPedido();
            lp.setVideojuego(v);
            lp.setNombreProducto(v.getNombre());          // copia: el pedido no cambia si cambia el catálogo
            lp.setPrecioUnitario(v.getPrecio());
            lp.setCantidad(lc.getCantidad());
            lp.setSubtotal(v.getPrecio().multiply(BigDecimal.valueOf(lc.getCantidad())).setScale(2, RoundingMode.HALF_UP));
            pedido.getLineas().add(lp);
            subtotal = subtotal.add(lp.getSubtotal());
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal envio = envioService.calcular(subtotal);

        long numero = secuencia.incrementAndGet();
        pedido.setId(numero);
        pedido.setCodigo(String.format("PED-%d-%04d", LocalDate.now().getYear(), numero));
        pedido.setUsuario(usuario);
        pedido.setFecha(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.PENDIENTE);
        pedido.setDireccionEnvio(direccion);
        pedido.setSubtotal(subtotal);
        pedido.setGastosEnvio(envio);
        pedido.setTotal(subtotal.add(envio).setScale(2, RoundingMode.HALF_UP));

        // Todo validado: ahora sí se modifica el estado de la tienda.
        for (LineaPedido lp : pedido.getLineas()) {
            videojuegoService.descontarStock(lp.getVideojuego(), lp.getCantidad());
        }
        carritoService.vaciar(usuario);
        pedidos.put(pedido.getId(), pedido);
        return aDetalle(pedido);
    }

    public List<PedidoResumenDto> listarMios(EstadoPedido estado) {
        Usuario usuario = usuarioActualService.obtenerUsuario();
        return pedidos.values().stream()
                .filter(p -> p.getUsuario().getId().equals(usuario.getId()))
                .filter(p -> estado == null || p.getEstado() == estado)
                .sorted(Comparator.comparing(Pedido::getFecha).reversed())
                .map(this::aResumen)
                .toList();
    }

    public PedidoDetalleDto detalleMio(Long id) {
        return aDetalle(obtenerMio(id));
    }

    /*
     * El cliente solo puede cancelar. Se repone el stock.
     */
    public synchronized PedidoDetalleDto cancelarMio(Long id) {
        Pedido pedido = obtenerMio(id);
        cambiarEstado(pedido, EstadoPedido.CANCELADO);
        return aDetalle(pedido);
    }

    // ---------------------------------------------------------------- administración

    public List<PedidoResumenDto> listarAdmin(EstadoPedido estado, LocalDate desde, LocalDate hasta, String email) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new PeticionInvalidaException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        String emailBuscado = email == null || email.isBlank() ? null : email.trim().toLowerCase();
        return pedidos.values().stream()
                .filter(p -> estado == null || p.getEstado() == estado)
                .filter(p -> desde == null || !p.getFecha().toLocalDate().isBefore(desde))
                .filter(p -> hasta == null || !p.getFecha().toLocalDate().isAfter(hasta))
                .filter(p -> emailBuscado == null || p.getUsuario().getEmail().contains(emailBuscado))
                .sorted(Comparator.comparing(Pedido::getFecha).reversed())
                .map(this::aResumen)
                .toList();
    }

    public PedidoDetalleDto detalleAdmin(Long id) {
        return aDetalle(obtenerCualquiera(id));
    }

    public synchronized PedidoDetalleDto cambiarEstadoAdmin(Long id, CambioEstadoDto dto) {
        if (dto == null || dto.getEstado() == null) {
            throw new PeticionInvalidaException("Indica el nuevo estado del pedido");
        }
        Pedido pedido = obtenerCualquiera(id);
        cambiarEstado(pedido, dto.getEstado());
        return aDetalle(pedido);
    }

    // ---------------------------------------------------------------- privados

    /**
     * Aplica la transición validada por el enumerado; si se cancela, repone el stock.
     */
    private void cambiarEstado(Pedido pedido, EstadoPedido nuevo) {
        if (!pedido.getEstado().puedeCambiarA(nuevo)) {
            throw new ConflictoException("No se puede pasar un pedido de " + pedido.getEstado()
                    + " a " + nuevo);
        }
        if (nuevo == EstadoPedido.CANCELADO) {
            for (LineaPedido lp : pedido.getLineas()) {
                videojuegoService.reponerStock(lp.getVideojuego(), lp.getCantidad());
            }
        }
        pedido.setEstado(nuevo);
    }

    private String elegirDireccion(ConfirmarPedidoDto dto, Usuario usuario) {
        if (dto != null && dto.getDireccionEnvio() != null && !dto.getDireccionEnvio().isBlank()) {
            return dto.getDireccionEnvio().trim();
        }
        if (usuario.getDireccionEnvio() != null && !usuario.getDireccionEnvio().isBlank()) {
            return usuario.getDireccionEnvio();
        }
        throw new PeticionInvalidaException(
                "Indica una dirección de envío en el pedido o guárdala en tu perfil");
    }

    /**
     * Un pedido de otro usuario responde igual que uno inexistente (404), para no revelar que existe.
     */
    private Pedido obtenerMio(Long id) {
        Usuario usuario = usuarioActualService.obtenerUsuario();
        Pedido pedido = id == null ? null : pedidos.get(id);
        if (pedido == null || !pedido.getUsuario().getId().equals(usuario.getId())) {
            throw new RecursoNoEncontradoException("No existe ningún pedido tuyo con id " + id);
        }
        return pedido;
    }

    private Pedido obtenerCualquiera(Long id) {
        Pedido pedido = id == null ? null : pedidos.get(id);
        if (pedido == null) {
            throw new RecursoNoEncontradoException("No existe ningún pedido con id " + id);
        }
        return pedido;
    }

    private PedidoResumenDto aResumen(Pedido p) {
        PedidoResumenDto dto = new PedidoResumenDto();
        dto.setId(p.getId());
        dto.setCodigo(p.getCodigo());
        dto.setEmailCliente(p.getUsuario().getEmail());
        dto.setFecha(p.getFecha());
        dto.setEstado(p.getEstado());
        dto.setNumeroArticulos(p.getLineas().stream().mapToInt(LineaPedido::getCantidad).sum());
        dto.setTotal(p.getTotal());
        return dto;
    }

    private PedidoDetalleDto aDetalle(Pedido p) {
        PedidoDetalleDto dto = new PedidoDetalleDto();
        dto.setId(p.getId());
        dto.setCodigo(p.getCodigo());
        dto.setEmailCliente(p.getUsuario().getEmail());
        dto.setFecha(p.getFecha());
        dto.setEstado(p.getEstado());
        dto.setDireccionEnvio(p.getDireccionEnvio());
        dto.setSubtotal(p.getSubtotal());
        dto.setGastosEnvio(p.getGastosEnvio());
        dto.setTotal(p.getTotal());
        for (LineaPedido lp : p.getLineas()) {
            LineaPedidoDto l = new LineaPedidoDto();
            l.setProductoId(lp.getVideojuego().getId());
            l.setNombreProducto(lp.getNombreProducto());
            l.setPrecioUnitario(lp.getPrecioUnitario());
            l.setCantidad(lp.getCantidad());
            l.setSubtotal(lp.getSubtotal());
            dto.getLineas().add(l);
        }
        return dto;
    }
}