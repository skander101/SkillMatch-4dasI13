package tn.esprit.skillmatch.commun.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "skillmatch.events";
    public static final String STATUS_CHANGED_QUEUE = "commun.status-changed";
    public static final String APPLICATION_SUBMITTED_QUEUE = "commun.application-submitted";
    public static final String ALERT_MATCHED_QUEUE = "commun.alert-matched";
    public static final String TEST_PASSED_QUEUE = "commun.test-passed";
    public static final String MESSAGE_SENT_QUEUE = "commun.message-sent";

    @Bean
    public TopicExchange skillmatchEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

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
    public Binding statusChangedBinding(Queue statusChangedQueue, TopicExchange skillmatchEventsExchange) {
        return BindingBuilder.bind(statusChangedQueue).to(skillmatchEventsExchange).with("StatusChanged");
    }

    @Bean
    public Binding applicationSubmittedBinding(Queue applicationSubmittedQueue, TopicExchange skillmatchEventsExchange) {
        return BindingBuilder.bind(applicationSubmittedQueue).to(skillmatchEventsExchange).with("ApplicationSubmitted");
    }

    @Bean
    public Binding alertMatchedBinding(Queue alertMatchedQueue, TopicExchange skillmatchEventsExchange) {
        return BindingBuilder.bind(alertMatchedQueue).to(skillmatchEventsExchange).with("AlertMatched");
    }

    @Bean
    public Binding testPassedBinding(Queue testPassedQueue, TopicExchange skillmatchEventsExchange) {
        return BindingBuilder.bind(testPassedQueue).to(skillmatchEventsExchange).with("TestPassed");
    }

    @Bean
    public Binding messageSentBinding(Queue messageSentQueue, TopicExchange skillmatchEventsExchange) {
        return BindingBuilder.bind(messageSentQueue).to(skillmatchEventsExchange).with("MessageSent");
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
