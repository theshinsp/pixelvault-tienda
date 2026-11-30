package es.pixelvault.tienda.dto;

/* Cuerpo opcional de POST /api/pedidos. Si no se envía dirección se usa la del perfil. */
public class ConfirmarPedidoDto {

    private String direccionEnvio;

    public ConfirmarPedidoDto() {
    }

    public String getDireccionEnvio() {
        return direccionEnvio;
    }

    public void setDireccionEnvio(String direccionEnvio) {
        this.direccionEnvio = direccionEnvio;
    }
}