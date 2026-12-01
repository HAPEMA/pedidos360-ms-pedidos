package cl.duoc.pedidos.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Declaración de los tópicos que publica este servicio (solo configuración, sin lógica).
 * Con app.kafka.enabled=false no se declara nada y el servicio no se conecta a Kafka.
 */
@Configuration
@EnableConfigurationProperties(KafkaAdopcionProperties.class)
public class KafkaTopicsConfig {

    @Bean
    @ConditionalOnProperty(prefix = "app.kafka", name = "enabled", havingValue = "true")
    public KafkaAdmin.NewTopics topicosAdopcion(KafkaAdopcionProperties props) {
        return new KafkaAdmin.NewTopics(topico(props.topics().eventos()), topico(props.topics().estado()));
    }

    static NewTopic topico(KafkaAdopcionProperties.Topic t) {
        TopicBuilder builder = TopicBuilder.name(t.nombre())
                .partitions(t.particiones())
                .replicas(t.replicas())
                .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(t.minInsyncReplicas()))
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, t.cleanupPolicy());
        if (t.retencion() != null) {
            builder.config(TopicConfig.RETENTION_MS_CONFIG, String.valueOf(t.retencion().toMillis()));
        }
        return builder.build();
    }
}
