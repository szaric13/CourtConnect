package com.courtconnect.config;

import com.courtconnect.realtime.RealtimeRelay;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RealtimeConfig {

    @Bean
    public RedisMessageListenerContainer realtimeListener(RedisConnectionFactory connectionFactory,
                                                          RealtimeRelay relay) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(relay, new ChannelTopic(RealtimeRelay.CHANNEL));
        return container;
    }
}
