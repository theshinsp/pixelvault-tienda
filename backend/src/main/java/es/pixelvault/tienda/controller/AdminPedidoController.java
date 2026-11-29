package es.pixelvault.tienda.controller;

import es.pixelvault.tienda.dto.CambioEstadoDto;
import es.pixelvault.tienda.dto.PedidoDetalleDto;
import es.pixelvault.tienda.dto.PedidoResumenDto;
import es.pixelvault.tienda.model.EstadoPedido;
import es.pixelvault.tienda.service.PedidoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/pedidos")
public class AdminPedidoController {

    private final PedidoService pedidoService;

    public AdminPedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @GetMapping
    public ResponseEntity<List<PedidoResumenDto>> listar(
            @RequestParam(required = false) EstadoPedido estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String email) {
        return ResponseEntity.ok(pedidoService.listarAdmin(estado, desde, hasta, email));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PedidoDetalleDto> detalle(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.detalleAdmin(id));
    }

    @PutMapping("/{id}/estado")
    public ResponseEntity<PedidoDetalleDto> cambiarEstado(@PathVariable Long id, @RequestBody CambioEstadoDto dto) {
        return ResponseEntity.ok(pedidoService.cambiarEstadoAdmin(id, dto));
    }
}