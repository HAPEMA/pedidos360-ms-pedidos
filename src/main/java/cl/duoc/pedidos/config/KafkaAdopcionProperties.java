package cl.duoc.pedidos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Valores de app.kafka.* (application.yml): único lugar donde viven los nombres y parámetros de los tópicos. */
@ConfigurationProperties(prefix = "app.kafka")
public record KafkaAdopcionProperties(boolean enabled, Topics topics) {

    public record Topics(Topic eventos, Topic estado) {
    }

    public record Topic(String nombre, int particiones, short replicas, int minInsyncReplicas,
                        String cleanupPolicy, Duration retencion) {
    }
}
