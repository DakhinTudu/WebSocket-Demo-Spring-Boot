# WebSocket Application in Spring Boot

This README provides a comprehensive overview of how WebSockets are implemented in this Spring Boot application, including the request flow, explanations of critical code lines, and a deep-dive architectural guide.

## The WebSocket Message Flow

1. **Connection Initiation**: The client initiates an HTTP GET request to the server's WebSocket endpoint (e.g., `/ws`).
2. **HTTP Upgrade Handshake**: The server responds with an HTTP `101 Switching Protocols` status, upgrading the standard HTTP connection to a persistent, bidirectional WebSocket TCP connection.
3. **STOMP Protocol Binding**: Both the client and server begin communicating using STOMP (Simple Text Oriented Messaging Protocol) over the open WebSocket connection. This adds structured routing (like topics and queues) instead of just raw byte streams.
4. **Subscription**: The client sends a STOMP `SUBSCRIBE` frame to a specific topic (e.g., `/topic/public`) to listen for incoming messages.
5. **Message Sending**: When a user sends a message, the client sends a STOMP `SEND` frame to an application destination (e.g., `/app/chat.sendMessage`).
6. **Message Routing**:
    - The Spring Boot server receives the message and routes it to the corresponding `@MessageMapping` annotated method in the controller.
    - The controller processes the message and returns a payload.
    - The `@SendTo` annotation dictates that the message broker should broadcast this returned payload to all clients subscribed to `/topic/public`.
7. **Message Reception**: All subscribed clients receive the message through a STOMP `MESSAGE` frame and update their UI accordingly.

## Important Code Lines Explained

### `WebSocketConfig.java`
```java
@Configuration
@EnableWebSocketMessageBroker // Enables WebSocket message handling, backed by a message broker.
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Registers the HTTP endpoint that clients will use to initiate the WebSocket handshake.
        // `withSockJS()` provides fallback options for browsers that don't support WebSockets natively.
        registry.addEndpoint("/ws").withSockJS(); 
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Enables an in-memory message broker to carry messages back to the client on destinations prefixed with "/topic".
        config.enableSimpleBroker("/topic");
        
        // Defines the prefix for messages that are bound for methods annotated with `@MessageMapping`.
        // e.g., A client sending to `/app/chat.sendMessage` will be routed to a controller.
        config.setApplicationDestinationPrefixes("/app");
    }
}
```

### `ChatController.java` (Example)
```java
@Controller
public class ChatController {

    // Binds the STOMP destination "/app/chat.sendMessage" to this specific method.
    @MessageMapping("/chat.sendMessage") 
    // Instructs the message broker to broadcast the method's return value to all subscribers of "/topic/public".
    @SendTo("/topic/public") 
    public ChatMessage sendMessage(@Payload ChatMessage chatMessage) {
        return chatMessage;
    }
}
```

---

# 🚀 The Definitive Guide to WebSockets in Spring Boot (Deep Dive)

As a senior engineer, I'm going to take you behind the scenes. We won't just look at "how" to write the code, but "how it works" under the hood, why we make certain architectural choices, and how to build for production.

---

## 1. The Anatomy of a WebSocket Connection

### A. The "Handshake" (HTTP Upgrade)
WebSockets start their life as a standard HTTP request. This is crucial because it allows them to pass through firewalls and proxies that expect HTTP (port 80/443).

**The Request:**
```http
GET /ws HTTP/1.1
Host: example.com
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Version: 13
```

**The Response (101 Switching Protocols):**
```http
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
```
*After this 101 response, the TCP connection remains open, and both sides stop speaking HTTP and start speaking the binary WebSocket protocol.*

---

## 2. STOMP: The Secret Sauce
Raw WebSockets are just "pipes" for bytes. They don't have "routes" or "topics." To make them useful for Spring Boot, we use **STOMP** (Simple Text Oriented Messaging Protocol).

### The STOMP Frame
A message sent over a WebSocket using STOMP looks like this:
```text
SEND
destination:/app/chat.send
content-type:application/json

{"content":"Hello!"}
^@
```
-   **Command**: `SEND`, `SUBSCRIBE`, `CONNECT`, `DISCONNECT`.
-   **Headers**: Destination, content-type, etc.
-   **Body**: Your JSON data.
-   **^@**: The null character (end of frame).

---

## 3. WebSockets vs. Redis vs. Kafka (Architectural Level)

| Dimension | WebSockets | Redis Pub/Sub | Kafka |
| :--- | :--- | :--- | :--- |
| **Model** | **Point-to-Multipoint (Live)** | **Publisher-Subscriber** | **Distributed Log** |
| **State** | Stateful (Connection is alive) | Stateless | Stateless |
| **Messaging Pattern** | Request/Response or Fire & Forget | Fire & Forget | Pull-based (Consumer groups) |
| **Scalability** | Harder (Sticky sessions needed) | High (Vertical/Horizontal) | Extreme (Horizontal partitioning) |
| **Message Ordering** | Guaranteed per connection | Not strictly guaranteed | Guaranteed within a partition |

### The "Pro" Architecture:
In a real-world enterprise app, you don't choose one; you use all three:
1.  **Kafka**: Receives events from external systems (e.g., a payment gateway).
2.  **Redis**: Acts as the "Backplane." When a message hits one Spring Boot instance, it broadcasts to Redis so *all* other Spring Boot instances hear it.
3.  **WebSockets**: Each Spring Boot instance then pushes the message to the specific browsers connected to *that* instance.

---

## 4. Deep Dive into Spring Boot Configuration

### The Configuration Class
```java
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // 1. Memory-based message broker
        config.enableSimpleBroker("/topic", "/queue");
        
        // 2. Prefix for messages bound for methods annotated with @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
        
        // 3. (Advanced) For private messages
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .withSockJS(); // Fallback for browsers without WS support
    }
}
```

### Key Concepts:
-   **`/topic`**: Use this for **Broadcasting** (One to Many). Everyone listening to `/topic/news` gets the same message.
-   **`/queue`**: Use this for **Point-to-Point** (One to One). Usually used for private chats or notifications.
-   **`/user`**: A special prefix handled by Spring to send messages to a specific authenticated user session.

---

## 5. Security: The Hard Part
Since WebSockets don't send headers on every message like REST, security is handled during the **Handshake** or via a **Channel Interceptor**.

### Using an Interceptor for JWT:
```java
@Order(Ordered.HIGHEST_PRECEDENCE + 99)
public class AuthChannelInterceptor implements ChannelInterceptor {
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader("Authorization");
            // Validate token and set user in context
        }
        return message;
    }
}
```

---

## 6. Advanced Scaling: The External Broker
The `enableSimpleBroker` is just a simple loop in memory. It won't work if you have more than one server instance. For production, you switch to a **Full Message Broker** like RabbitMQ.

**How to switch:**
Instead of `enableSimpleBroker`, use:
```java
config.enableStompBrokerRelay("/topic", "/queue")
      .setRelayHost("localhost")
      .setRelayPort(61613)
      .setClientLogin("guest")
      .setClientPasscode("guest");
```

---

## 7. Error Handling & Lifecycle Events
Spring allows you to listen for when users connect or disconnect using `EventListener`.

```java
@Component
public class WebSocketEventListener {
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String username = (String) headerAccessor.getSessionAttributes().get("username");
        // Notify others that this user left the chat
    }
}
```

---

## 8. Summary Checklist for Production
1.  **Heartbeats**: Ensure the client and server send "pings" to keep the connection alive (enabled by default in STOMP).
2.  **Binary Messages**: If you need to send files/images, don't use STOMP; use raw WebSockets or a separate REST endpoint.
3.  **Compression**: Enable WebSocket compression to save bandwidth.
4.  **Sticky Sessions**: If using a Load Balancer (Nginx/AWS), ensure Sticky Sessions are ON so the client stays on the same server for the handshake and the WS connection.
