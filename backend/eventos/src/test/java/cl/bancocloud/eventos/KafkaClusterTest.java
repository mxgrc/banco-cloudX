package cl.bancocloud.eventos;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.kafka.core.*;
import org.springframework.kafka.test.EmbeddedKafkaZKBroker;
import org.springframework.kafka.test.utils.KafkaTestUtils;

class KafkaClusterTest {
    @Test void threeReplicasBalanceAndSurviveOneBrokerFailure() throws Exception {
        var broker = new EmbeddedKafkaZKBroker(3, true, 3);
        broker.brokerProperties(Map.of("auto.create.topics.enable", "false",
                "offsets.topic.replication.factor", "3", "default.replication.factor", "3",
                "min.insync.replicas", "2", "group.initial.rebalance.delay.ms", "0"));
        broker.afterPropertiesSet();
        var properties = KafkaTestUtils.producerProps(broker);
        properties.put("acks", "all");
        properties.put("enable.idempotence", true);
        var producer = new DefaultKafkaProducerFactory<String, String>(properties,
                new StringSerializer(), new StringSerializer());
        var template = new KafkaTemplate<>(producer);
        String topic = "banco.cluster-test";
        try (var admin = AdminClient.create(Map.of("bootstrap.servers", broker.getBrokersAsString()))) {
            admin.createTopics(List.of(new NewTopic(topic, 3, (short) 3)
                    .configs(Map.of("min.insync.replicas", "2")))).all().get(30, TimeUnit.SECONDS);
            awaitIsr(admin, topic, 3);
            var props = KafkaTestUtils.consumerProps("test-balance", "false", broker);
            var factory = new DefaultKafkaConsumerFactory<String, String>(props,
                    new StringDeserializer(), new StringDeserializer());
            try (Consumer<String, String> first = factory.createConsumer();
                 Consumer<String, String> second = factory.createConsumer()) {
                first.subscribe(List.of(topic));
                second.subscribe(List.of(topic));
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
                while (System.nanoTime() < deadline) {
                    first.poll(Duration.ofMillis(100));
                    second.poll(Duration.ofMillis(100));
                    if (!first.assignment().isEmpty() && !second.assignment().isEmpty()) break;
                }
                assertFalse(first.assignment().isEmpty());
                assertFalse(second.assignment().isEmpty());
                Set<TopicPartition> overlap = new HashSet<>(first.assignment());
                overlap.retainAll(second.assignment());
                assertTrue(overlap.isEmpty(), "Una partición no se asigna a dos miembros del mismo grupo");
                Set<TopicPartition> combined = new HashSet<>(first.assignment());
                combined.addAll(second.assignment());
                assertEquals(3, combined.size());
            }
            broker.getKafkaServer(2).shutdown();
            broker.getKafkaServer(2).awaitShutdown();
            awaitIsr(admin, topic, 2);
            for (int partition = 0; partition < 3; partition++) {
                var result = template.send(topic, partition, "key", "after-failure").get(30, TimeUnit.SECONDS);
                assertEquals(partition, result.getRecordMetadata().partition());
            }
        } finally {
            producer.destroy();
            broker.destroy();
        }
    }

    private void awaitIsr(AdminClient admin, String topic, int expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() < deadline) {
            var description = admin.describeTopics(List.of(topic)).allTopicNames()
                    .get(10, TimeUnit.SECONDS).get(topic);
            if (description.partitions().stream().allMatch(p -> p.replicas().size() == 3 && p.isr().size() == expected)) return;
            Thread.sleep(200);
        }
        fail("No se alcanzó ISR " + expected + " con tres réplicas");
    }
}
