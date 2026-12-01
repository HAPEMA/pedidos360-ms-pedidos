package cl.duoc.pedidos.event.kafka;

import java.time.Instant;

/**
 * Mensaje del tópico de estado (compactado): la foto actual de un pedido. La clave es el pedidoId, así que
 * Kafka conserva el último valor de cada pedido. Al eliminar el pedido se envía un valor nulo (tombstone).
 */
public record EstadoPedidoEvento(Long pedidoId, String estado, Long especieId, String especieNombre, Integer cantidad,
                                 Integer total, Instant actualizadoEn) {
}
