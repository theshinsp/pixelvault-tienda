package es.pixelvault.tienda.dto;

import es.pixelvault.tienda.model.EstadoPedido;

public class CambioEstadoDto {

    private EstadoPedido estado;

    public CambioEstadoDto() {
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }
}