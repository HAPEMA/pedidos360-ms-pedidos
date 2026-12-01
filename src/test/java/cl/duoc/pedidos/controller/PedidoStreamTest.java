package cl.duoc.pedidos.controller;

import cl.duoc.pedidos.client.CatalogoClient;
import cl.duoc.pedidos.config.CognitoAuthoritiesConverter;
import cl.duoc.pedidos.config.KafkaAdopcionProperties;
import cl.duoc.pedidos.dto.EspecieDto;
import cl.duoc.pedidos.event.kafka.AdopcionEvento;
import cl.duoc.pedidos.event.kafka.EstadoPedidoEvento;
import cl.duoc.pedidos.event.kafka.TipoEventoAdopcion;
import cl.duoc.pedidos.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.kafka.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class PedidoStreamTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private PedidoRepository repository;
    @Autowired
    private KafkaAdopcionProperties props;

    @MockitoBean
    private CatalogoClient catalogoClient;
    @MockitoBean
    private RabbitTemplate rabbitTemplate;
    @MockitoBean
    private KafkaTemplate<Object, Object> kafkaTemplate;
    @MockitoBean
    private KafkaAdmin kafkaAdmin;

    @BeforeEach
    void preparar() {
        repository.deleteAll();
        given(catalogoClient.obtenerEspecie(any(), anyString()))
                .willReturn(new EspecieDto(1L, "Perro", 1000, 10));
        given(kafkaTemplate.send(anyString(), any(), any())).willReturn(new CompletableFuture<>());
    }

    private void crearPedido() throws Exception {
        mvc.perform(post("/api/pedidos").with(jwt().jwt(j -> j.tokenValue("t").subject("sub-123")
                                .claim("username", "ana").claim("scope", "pedidos360-api/write"))
                        .authorities(new CognitoAuthoritiesConverter()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"especieId\":1,\"cantidad\":2}"))
                .andExpect(status().isCreated());
    }

    @Test
    void crearPublicaElEventoYElEstadoConElPedidoComoClave() throws Exception {
        crearPedido();
        String clave = String.valueOf(repository.findAll().get(0).getId());

        ArgumentCaptor<Object> evento = ArgumentCaptor.forClass(Object.class);
        verify(kafkaTemplate, timeout(3000)).send(eq(props.topics().eventos().nombre()), eq(clave), evento.capture());
        AdopcionEvento e = (AdopcionEvento) evento.getValue();
        assertThat(e.tipo()).isEqualTo(TipoEventoAdopcion.PEDIDO_CREADO);
        assertThat(e.usuarioSub()).isEqualTo("sub-123");
        assertThat(e.total()).isEqualTo(2000);
        assertThat(e.eventoId()).isNotBlank();

        ArgumentCaptor<Object> estado = ArgumentCaptor.forClass(Object.class);
        verify(kafkaTemplate, timeout(3000)).send(eq(props.topics().estado().nombre()), eq(clave), estado.capture());
        assertThat(((EstadoPedidoEvento) estado.getValue()).estado()).isEqualTo("PENDIENTE");
    }

    @Test
    void siKafkaFallaLaRespuestaSigueSiendo201() throws Exception {
        given(kafkaTemplate.send(anyString(), any(), any())).willThrow(new IllegalStateException("broker caído"));
        crearPedido();
        assertThat(repository.findAll()).hasSize(1);
    }
}
