package es.pixelvault.tienda.dto;

import es.pixelvault.tienda.model.EstadoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/*
 * Versión corta de un pedido para listados.
 */
public class PedidoResumenDto {

    private Long id;
    private String codigo;
    private String emailCliente;
    private LocalDateTime fecha;
    private EstadoPedido estado;
    private int numeroArticulos;
    private BigDecimal total;

    public PedidoResumenDto() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getEmailCliente() {
        return emailCliente;
    }

    public void setEmailCliente(String emailCliente) {
        this.emailCliente = emailCliente;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }

    public int getNumeroArticulos() {
        return numeroArticulos;
    }

    public void setNumeroArticulos(int numeroArticulos) {
        this.numeroArticulos = numeroArticulos;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }
}