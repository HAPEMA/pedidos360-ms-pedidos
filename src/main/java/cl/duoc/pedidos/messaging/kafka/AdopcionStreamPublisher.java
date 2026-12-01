package cl.duoc.pedidos.messaging.kafka;

import cl.duoc.pedidos.config.KafkaAdopcionProperties;
import cl.duoc.pedidos.dto.PedidoResponse;
import cl.duoc.pedidos.event.kafka.AdopcionEvento;
import cl.duoc.pedidos.event.kafka.EstadoPedidoEvento;
import cl.duoc.pedidos.event.kafka.TipoEventoAdopcion;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Productor Kafka del ciclo de vida de la adopción. Sin lógica de negocio y complementario a RabbitMQ.
 * Nunca bloquea ni hace fallar la request HTTP: el envío ocurre en un hilo propio y los errores se registran.
 * Un solo hilo mantiene el orden de los eventos de un mismo pedido.
 */
@Component
public class AdopcionStreamPublisher {

    static final int VERSION_ESQUEMA = 1;
    private static final int MAXIMO_PENDIENTES = 1000;
    private static final Logger log = LoggerFactory.getLogger(AdopcionStreamPublisher.class);

    private final KafkaTemplate<Object, Object> kafka;
    private final KafkaAdopcionProperties props;
    private final ExecutorService executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(MAXIMO_PENDIENTES));

    public AdopcionStreamPublisher(KafkaTemplate<Object, Object> kafka, KafkaAdopcionProperties props) {
        this.kafka = kafka;
        this.props = props;
    }

    public void pedidoCreado(PedidoResponse pedido, String usuarioSub) {
        publicarCambio(TipoEventoAdopcion.PEDIDO_CREADO, pedido, usuarioSub);
    }

    public void animalAsignado(PedidoResponse pedido, String usuarioSub) {
        publicarCambio(TipoEventoAdopcion.ANIMAL_ASIGNADO, pedido, usuarioSub);
    }

    public void adopcionConfirmada(PedidoResponse pedido, String usuarioSub) {
        publicarCambio(TipoEventoAdopcion.ADOPCION_CONFIRMADA, pedido, usuarioSub);
    }

    /** Deja constancia en el historial y borra la clave del tópico compactado con un tombstone. */
    public void pedidoEliminado(Long pedidoId) {
        enviar(props.topics().eventos().nombre(), pedidoId, new AdopcionEvento(UUID.randomUUID().toString(),
                VERSION_ESQUEMA, TipoEventoAdopcion.PEDIDO_ELIMINADO, pedidoId, null, null, null, null, null,
                Instant.now()));
        enviar(props.topics().estado().nombre(), pedidoId, null);
    }

    private void publicarCambio(TipoEventoAdopcion tipo, PedidoResponse p, String usuarioSub) {
        Instant ahora = Instant.now();
        enviar(props.topics().eventos().nombre(), p.id(), new AdopcionEvento(UUID.randomUUID().toString(),
                VERSION_ESQUEMA, tipo, p.id(), p.especieId(), p.especieNombre(), p.cantidad(), p.total(),
                usuarioSub, ahora));
        enviar(props.topics().estado().nombre(), p.id(), new EstadoPedidoEvento(p.id(), p.estado().name(),
                p.especieId(), p.especieNombre(), p.cantidad(), p.total(), ahora));
    }

    private void enviar(String topico, Long pedidoId, Object valor) {
        if (!props.enabled()) {
            return;
        }
        try {
            executor.execute(() -> enviarAhora(topico, String.valueOf(pedidoId), valor));
        } catch (RejectedExecutionException e) {
            log.error("Kafka: cola de envío llena, se descarta el mensaje. topico={} clave={}", topico, pedidoId);
        }
    }

    private void enviarAhora(String topico, String clave, Object valor) {
        try {
            kafka.send(topico, clave, valor).whenComplete((resultado, error) -> {
                if (error != null) {
                    log.error("Kafka: no se pudo publicar. topico={} clave={} causa={}", topico, clave, error.toString());
                } else if (resultado != null && resultado.getRecordMetadata() != null) {
                    log.info("Kafka: publicado topico={} particion={} offset={} clave={}", topico,
                            resultado.getRecordMetadata().partition(), resultado.getRecordMetadata().offset(), clave);
                }
            });
        } catch (Exception e) {
            // El dato ya está en la BD: una caída de Kafka no puede afectar a la operación del usuario.
            log.error("Kafka: no se pudo publicar. topico={} clave={} causa={}", topico, clave, e.toString());
        }
    }

    @PreDestroy
    void cerrar() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
    }
}
