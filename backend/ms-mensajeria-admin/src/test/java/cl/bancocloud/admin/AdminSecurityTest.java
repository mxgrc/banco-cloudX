package cl.bancocloud.admin;

import java.util.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.KafkaFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:admin", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.kafka.bootstrap-servers=localhost:9092",
        "banco.messaging.enabled=false"})
@AutoConfigureMockMvc
class AdminSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder decoder;
    @MockitoBean AdminClient admin;

    @Test void anonymousCannotReadKafkaOrRabbit() throws Exception {
        mvc.perform(get("/api/admin/kafka/topics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/rabbit/queues/banco.test")).andExpect(status().isUnauthorized());
    }
    @Test void clientCannotAdministerAndAdminNeedsScope() throws Exception {
        mvc.perform(get("/api/admin/kafka/topics").with(jwt().authorities(
                new SimpleGrantedAuthority("ROLE_CLIENTE"), new SimpleGrantedAuthority("SCOPE_banco-cloud-access"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/kafka/topics").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(admin);
    }
    @Test void authorizedAdminSeesOnlyBankTopics() throws Exception {
        var result=mock(ListTopicsResult.class);
        when(result.names()).thenReturn(KafkaFuture.completedFuture(Set.of("banco.beneficios.v1","__consumer_offsets","other.topic")));
        when(admin.listTopics()).thenReturn(result);
        mvc.perform(get("/api/admin/kafka/topics").with(jwt().authorities(
                new SimpleGrantedAuthority("ROLE_ADMIN"),new SimpleGrantedAuthority("SCOPE_banco-cloud-access"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0]").value("banco.beneficios.v1"));
    }
    @Test void rejectsForeignTopicAndInvalidPartitionCountBeforeKafkaCall() throws Exception {
        mvc.perform(post("/api/admin/kafka/topics").with(jwt().authorities(
                new SimpleGrantedAuthority("ROLE_ADMIN"),new SimpleGrantedAuthority("SCOPE_banco-cloud-access")))
                .contentType("application/json")
                .content("{\"name\":\"foreign.topic\",\"partitions\":0,\"replicas\":3,\"retentionMs\":60000,\"cleanupPolicy\":\"delete\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(admin);
    }
}
