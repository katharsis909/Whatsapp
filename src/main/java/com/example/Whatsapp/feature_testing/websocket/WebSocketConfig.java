package com.example.Whatsapp.feature_testing.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final SingleUserWebSocketHandler singleUserWebSocketHandler;

    public WebSocketConfig(SingleUserWebSocketHandler singleUserWebSocketHandler) {
        this.singleUserWebSocketHandler = singleUserWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        //There can be various web socket objects for diff purpose, we wire diff endpoint to diff objects!!!!
            //This also means js connecting to below url would access backend of singleruserws handler & not any other websocket
        registry.addHandler(singleUserWebSocketHandler, "/ws/chat", "/ws/feature-testing/websocket").setAllowedOrigins("*");
    }
}
