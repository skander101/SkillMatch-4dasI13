package tn.esprit.skillmatch.alertes.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "alertes.messaging.enabled", havingValue = "true")
// Legacy queue names are retained to preserve pending messages during the move.
public class RabbitMQConfig {

    public static final String EXCHANGE = "skillmatch.events";
    public static final String STATUS_CHANGED_QUEUE = "commun.status-changed";
    public static final String APPLICATION_SUBMITTED_QUEUE = "commun.application-submitted";
    public static final String ALERT_MATCHED_QUEUE = "commun.alert-matched";
    public static final String TEST_PASSED_QUEUE = "commun.test-passed";
    public static final String MESSAGE_SENT_QUEUE = "commun.message-sent";



    @Bean
    public Queue statusChangedQueue() {
        return QueueBuilder.durable(STATUS_CHANGED_QUEUE).build();
    }

    @Bean
    public Queue applicationSubmittedQueue() {
        return QueueBuilder.durable(APPLICATION_SUBMITTED_QUEUE).build();
    }

    @Bean
    public Queue alertMatchedQueue() {
        return QueueBuilder.durable(ALERT_MATCHED_QUEUE).build();
    }

    @Bean
    public Queue testPassedQueue() {
        return QueueBuilder.durable(TEST_PASSED_QUEUE).build();
    }

    @Bean
    public Queue messageSentQueue() {
        return QueueBuilder.durable(MESSAGE_SENT_QUEUE).build();
    }

    @Bean
    public Binding statusChangedBinding(Queue statusChangedQueue, TopicExchange skillmatchExchange) {
        return BindingBuilder.bind(statusChangedQueue).to(skillmatchExchange).with("StatusChanged");
    }

    @Bean
    public Binding applicationSubmittedBinding(Queue applicationSubmittedQueue, TopicExchange skillmatchExchange) {
        return BindingBuilder.bind(applicationSubmittedQueue).to(skillmatchExchange).with("ApplicationSubmitted");
    }

    @Bean
    public Binding alertMatchedBinding(Queue alertMatchedQueue, TopicExchange skillmatchExchange) {
        return BindingBuilder.bind(alertMatchedQueue).to(skillmatchExchange).with("AlertMatched");
    }

    @Bean
    public Binding testPassedBinding(Queue testPassedQueue, TopicExchange skillmatchExchange) {
        return BindingBuilder.bind(testPassedQueue).to(skillmatchExchange).with("TestPassed");
    }

    @Bean
    public Binding messageSentBinding(Queue messageSentQueue, TopicExchange skillmatchExchange) {
        return BindingBuilder.bind(messageSentQueue).to(skillmatchExchange).with("MessageSent");
    }


}
