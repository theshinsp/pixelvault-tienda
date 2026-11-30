package es.pixelvault.tienda.controller;

import es.pixelvault.tienda.dto.ConfirmarPedidoDto;
import es.pixelvault.tienda.dto.PedidoDetalleDto;
import es.pixelvault.tienda.dto.PedidoResumenDto;
import es.pixelvault.tienda.model.EstadoPedido;
import es.pixelvault.tienda.service.PedidoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/*
 * Pedidos del usuario autenticado.
 */
@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    /*
     * El cuerpo es opcional: sin cuerpo se usa la dirección del perfil.
     */
    @PostMapping
    public ResponseEntity<PedidoDetalleDto> confirmar(@RequestBody(required = false) ConfirmarPedidoDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.confirmar(dto));
    }

    @GetMapping
    public ResponseEntity<List<PedidoResumenDto>> listar(@RequestParam(required = false) EstadoPedido estado) {
        return ResponseEntity.ok(pedidoService.listarMios(estado));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoDetalleDto> detalle(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.detalleMio(id));
    }

    @PutMapping("/{id}/cancelar")
    public ResponseEntity<PedidoDetalleDto> cancelar(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.cancelarMio(id));
    }
}