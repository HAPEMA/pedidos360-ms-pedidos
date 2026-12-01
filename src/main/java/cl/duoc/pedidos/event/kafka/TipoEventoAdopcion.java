package cl.duoc.pedidos.event.kafka;

/** Hechos del ciclo de vida de una adopción que se registran en el tópico de eventos. */
public enum TipoEventoAdopcion {
    PEDIDO_CREADO,
    ANIMAL_ASIGNADO,
    ADOPCION_CONFIRMADA,
    PEDIDO_ELIMINADO
}
