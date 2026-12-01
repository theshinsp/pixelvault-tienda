package es.pixelvault.tienda.controller;

import es.pixelvault.tienda.dto.AnadirLineaDto;
import es.pixelvault.tienda.dto.CantidadDto;
import es.pixelvault.tienda.dto.CarritoDto;
import es.pixelvault.tienda.service.CarritoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Carrito del usuario autenticado. Las rutas no llevan id de usuario. */
@RestController
@RequestMapping("/api/carrito")
public class CarritoController {

    private final CarritoService carritoService;

    public CarritoController(CarritoService carritoService) {
        this.carritoService = carritoService;
    }

    @GetMapping
    public ResponseEntity<CarritoDto> ver() {
        return ResponseEntity.ok(carritoService.ver());
    }

    @PostMapping("/lineas")
    public ResponseEntity<CarritoDto> anadir(@RequestBody AnadirLineaDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(carritoService.anadirLinea(dto));
    }

    @PutMapping("/lineas/{productoId}")
    public ResponseEntity<CarritoDto> cambiarCantidad(@PathVariable Long productoId, @RequestBody CantidadDto dto) {
        return ResponseEntity.ok(carritoService.cambiarCantidad(productoId, dto));
    }

    @DeleteMapping("/lineas/{productoId}")
    public ResponseEntity<CarritoDto> quitar(@PathVariable Long productoId) {
        return ResponseEntity.ok(carritoService.quitarLinea(productoId));
    }

    @DeleteMapping
    public ResponseEntity<CarritoDto> vaciar() {
        return ResponseEntity.ok(carritoService.vaciarMiCarrito());
    }
}
