package cl.duoc.pedidos.event.kafka;

import java.time.Instant;

/**
 * Mensaje del tópico de eventos (historial). La clave del registro es el pedidoId.
 *
 * @param eventoId      identificador único: permite a los consumidores descartar duplicados
 * @param version       versión del esquema, para poder evolucionarlo sin romper consumidores
 * @param tipo          qué pasó
 * @param pedidoId      pedido afectado (también es la clave: mantiene el orden por pedido)
 * @param especieId     especie adoptada (null en PEDIDO_ELIMINADO)
 * @param especieNombre nombre para mostrar sin consultar ms-catalogo
 * @param cantidad      ejemplares
 * @param total         monto en CLP
 * @param usuarioSub    claim "sub" del dueño del pedido (null si no se conoce)
 * @param ocurridoEn    instante del hecho
 */
public record AdopcionEvento(String eventoId, int version, TipoEventoAdopcion tipo, Long pedidoId, Long especieId,
                             String especieNombre, Integer cantidad, Integer total, String usuarioSub,
                             Instant ocurridoEn) {
}
