package es.pixelvault.tienda.service;

import es.pixelvault.tienda.dto.AnadirLineaDto;
import es.pixelvault.tienda.dto.CantidadDto;
import es.pixelvault.tienda.dto.CarritoDto;
import es.pixelvault.tienda.dto.LineaCarritoDto;
import es.pixelvault.tienda.exception.ConflictoException;
import es.pixelvault.tienda.exception.PeticionInvalidaException;
import es.pixelvault.tienda.exception.RecursoNoEncontradoException;
import es.pixelvault.tienda.model.Carrito;
import es.pixelvault.tienda.model.LineaCarrito;
import es.pixelvault.tienda.model.Usuario;
import es.pixelvault.tienda.model.Videojuego;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Carrito de la compra. Siempre trabaja con el usuario autenticado (las rutas no llevan id de usuario)
 * y calcula en el servidor todos los importes.
 *
 * Contrato con PedidoService: obtenerEntidad(usuario), vaciar(usuario) y detectarProblemas(carrito).
 */
@Service
public class CarritoService {

    private final VideojuegoService videojuegoService;
    private final UsuarioActualService usuarioActualService;
    private final EnvioService envioService;
    private final int maxUnidadesPorProducto;

    /** Un carrito por usuario, indexado por el id del usuario. */
    private final Map<Long, Carrito> carritos = new ConcurrentHashMap<>();

    public CarritoService(VideojuegoService videojuegoService,
                          UsuarioActualService usuarioActualService,
                          EnvioService envioService,
                          @Value("${tienda.carrito.max-unidades-por-producto:10}") int maxUnidadesPorProducto) {
        this.videojuegoService = videojuegoService;
        this.usuarioActualService = usuarioActualService;
        this.envioService = envioService;
        this.maxUnidadesPorProducto = maxUnidadesPorProducto;
    }

    // operaciones del cliente
    public synchronized CarritoDto ver() {
        return aDto(obtenerEntidad(usuarioActualService.obtenerUsuario()));
    }

    public synchronized CarritoDto anadirLinea(AnadirLineaDto dto) {
        if (dto == null || dto.getProductoId() == null) {
            throw new PeticionInvalidaException("Indica el productoId que quieres añadir");
        }
        int cantidad = validarCantidad(dto.getCantidad());

        Carrito carrito = obtenerEntidad(usuarioActualService.obtenerUsuario());
        Videojuego videojuego = videojuegoService.obtenerEntidad(dto.getProductoId()); // 404 si no existe
        LineaCarrito linea = buscarLinea(carrito, videojuego.getId());

        int nuevaCantidad = (linea == null ? 0 : linea.getCantidad()) + cantidad;
        comprobarDisponibilidad(videojuego, nuevaCantidad);

        if (linea == null) {
            carrito.getLineas().add(new LineaCarrito(videojuego, nuevaCantidad));
        } else {
            linea.setCantidad(nuevaCantidad);
        }
        return aDto(carrito);
    }

    public synchronized CarritoDto cambiarCantidad(Long productoId, CantidadDto dto) {
        int cantidad = validarCantidad(dto == null ? null : dto.getCantidad());

        Carrito carrito = obtenerEntidad(usuarioActualService.obtenerUsuario());
        LineaCarrito linea = buscarLinea(carrito, productoId);
        if (linea == null) {
            throw new RecursoNoEncontradoException("El producto " + productoId + " no está en tu carrito");
        }
        comprobarDisponibilidad(linea.getVideojuego(), cantidad);
        linea.setCantidad(cantidad);
        return aDto(carrito);
    }

    public synchronized CarritoDto quitarLinea(Long productoId) {
        Carrito carrito = obtenerEntidad(usuarioActualService.obtenerUsuario());
        LineaCarrito linea = buscarLinea(carrito, productoId);
        if (linea == null) {
            throw new RecursoNoEncontradoException("El producto " + productoId + " no está en tu carrito");
        }
        carrito.getLineas().remove(linea);
        return aDto(carrito);
    }

    public synchronized CarritoDto vaciarMiCarrito() {
        Carrito carrito = obtenerEntidad(usuarioActualService.obtenerUsuario());
        carrito.getLineas().clear();
        return aDto(carrito);
    }

    // contrato con PedidoService

    /** Devuelve el carrito del usuario (lo crea vacío la primera vez). */
    public synchronized Carrito obtenerEntidad(Usuario usuario) {
        return carritos.computeIfAbsent(usuario.getId(), id -> new Carrito(usuario));
    }

    public synchronized void vaciar(Usuario usuario) {
        obtenerEntidad(usuario).getLineas().clear();
    }

    /**
     * Lista, en lenguaje de usuario, los problemas que impiden confirmar el carrito:
     * productos retirados o con menos stock del que hay en el carrito.
     * Lista vacía = el carrito se puede confirmar.
     */
    public List<String> detectarProblemas(Carrito carrito) {
        List<String> problemas = new ArrayList<>();
        for (LineaCarrito linea : carrito.getLineas()) {
            Videojuego v = linea.getVideojuego();
            if (!v.isActivo()) {
                problemas.add("«" + v.getNombre() + "» ya no está disponible: quítalo del carrito");
            } else if (v.getStock() <= 0) {
                problemas.add("«" + v.getNombre() + "» está agotado: quítalo del carrito");
            } else if (v.getStock() < linea.getCantidad()) {
                problemas.add("«" + v.getNombre() + "»: solo quedan " + v.getStock()
                        + " unidad(es) y tienes " + linea.getCantidad() + " en el carrito");
            }
        }
        return problemas;
    }

    // privados

    private int validarCantidad(Integer cantidad) {
        if (cantidad == null || cantidad < 1) {
            throw new PeticionInvalidaException("La cantidad mínima es 1");
        }
        return cantidad;
    }

    /** Un producto retirado, sin stock suficiente o por encima del máximo configurado da 409. */
    private void comprobarDisponibilidad(Videojuego v, int cantidadTotal) {
        if (!v.isActivo()) {
            throw new ConflictoException("«" + v.getNombre() + "» ya no está disponible");
        }
        if (cantidadTotal > maxUnidadesPorProducto) {
            throw new ConflictoException("Solo puedes comprar hasta " + maxUnidadesPorProducto
                    + " unidades de cada producto");
        }
        if (cantidadTotal > v.getStock()) {
            throw new ConflictoException("«" + v.getNombre() + "»: solo quedan " + v.getStock() + " unidad(es)");
        }
    }

    private LineaCarrito buscarLinea(Carrito carrito, Long productoId) {
        return carrito.getLineas().stream()
                .filter(l -> l.getVideojuego().getId().equals(productoId))
                .findFirst()
                .orElse(null);
    }

    private CarritoDto aDto(Carrito carrito) {
        CarritoDto dto = new CarritoDto();
        BigDecimal subtotal = BigDecimal.ZERO;
        int articulos = 0;

        for (LineaCarrito linea : carrito.getLineas()) {
            Videojuego v = linea.getVideojuego();
            BigDecimal subtotalLinea = v.getPrecio()
                    .multiply(BigDecimal.valueOf(linea.getCantidad()))
                    .setScale(2, RoundingMode.HALF_UP);

            LineaCarritoDto l = new LineaCarritoDto();
            l.setProductoId(v.getId());
            l.setSku(v.getSku());
            l.setNombre(v.getNombre());
            l.setImagenUrl(v.getImagenUrl());
            l.setPrecioUnitario(v.getPrecio());
            l.setCantidad(linea.getCantidad());
            l.setSubtotal(subtotalLinea);
            l.setStockDisponible(v.getStock());
            dto.getLineas().add(l);

            subtotal = subtotal.add(subtotalLinea);
            articulos += linea.getCantidad();
        }

        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal envio = envioService.calcular(subtotal);
        List<String> avisos = detectarProblemas(carrito);

        dto.setNumeroArticulos(articulos);
        dto.setSubtotal(subtotal);
        dto.setGastosEnvio(envio);
        dto.setTotal(subtotal.add(envio).setScale(2, RoundingMode.HALF_UP));
        dto.setFaltaParaEnvioGratis(envioService.faltaParaEnvioGratis(subtotal));
        dto.setAvisos(avisos);
        dto.setConfirmable(!carrito.getLineas().isEmpty() && avisos.isEmpty());
        return dto;
    }
}
