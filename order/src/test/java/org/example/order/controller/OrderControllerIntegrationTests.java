package org.example.order.controller;

import org.example.order.event.OrderCreatedEvent;
import org.example.order.repository.OrderRepository;
import org.example.order.support.PostgresTestConfig;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.example.order.dto.OrderItemDTO;
import org.example.order.dto.OrderRequestDTO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;

// Explicit WireMock static imports to avoid wildcard conflicts
import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

// Explicit MockMvc request builder static imports
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class OrderControllerIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @MockitoBean
    private KafkaTemplate<String, OrderCreatedEvent> kafkaTemplate;

    private static WireMockServer wireMockServer;
    private static String USER_ID;

    private String generateRandomUUID() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(0);
        wireMockServer.start();
    }

    @AfterAll
    static void stopWireMock() {
        wireMockServer.stop();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("product-service.url", wireMockServer::baseUrl);
    }

    @BeforeEach
    void Setup() {
        wireMockServer.resetAll();
        USER_ID = generateRandomUUID();
        orderRepository.deleteAll();
    }

    @Test
    void openApiDocumentsUsernameHeaderForOrderOperations() throws Exception {
        String apiDocs = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode paths = objectMapper.readTree(apiDocs).path("paths");
        String[][] operations = {
                {"/api/orders", "post"},
                {"/api/orders", "get"},
                {"/api/orders/{id}", "get"},
                {"/api/orders/{id}", "put"},
                {"/api/orders/{id}", "delete"},
                {"/api/orders/{id}/status", "patch"},
                {"/api/orders/{id}/history", "get"}
        };

        for (String[] operation : operations) {
            JsonNode parameters = paths.path(operation[0]).path(operation[1]).path("parameters");
            boolean hasUsernameHeader = StreamSupport.stream(parameters.spliterator(), false)
                    .anyMatch(parameter -> "X-Auth-Username".equals(parameter.path("name").asText())
                            && "header".equals(parameter.path("in").asText()));
            assertTrue(hasUsernameHeader, "Missing X-Auth-Username header for "
                    + operation[1].toUpperCase() + " " + operation[0]);
        }
    }

    @Test
    void whenCreateOrder_thenSuccessfullyCallsProductServiceAndSavesOrder() throws Exception {
        // WireMock's 'get' is called explicitly using its class or by selecting imports carefully.
        // To prevent conflict, you can also prefix WireMock static calls with WireMock.get(...)
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        OrderItemDTO itemRequest = new OrderItemDTO(1L, 2);
        OrderRequestDTO orderRequest = new OrderRequestDTO(List.of(itemRequest));

        mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(USER_ID))
                .andExpect(jsonPath("$.totalPrice").value(2400.00))
                .andExpect(jsonPath("$.items[0].productId").value(1))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].price").value(1200.00));

        wireMockServer.verify(getRequestedFor(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID)));
    }

    @Test
    void whenGetOrdersByUsername_thenReturnsOrderList() throws Exception {
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        OrderItemDTO itemRequest = new OrderItemDTO(1L, 1);
        OrderRequestDTO orderRequest = new OrderRequestDTO(List.of(itemRequest));

        mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated());

        // MockMvc GET request
        mockMvc.perform(get("/api/orders")
                        .header("X-Auth-Username", USER_ID))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(USER_ID));
    }

    @Test
    void whenUpdateOrder_thenSuccessfullyUpdatesAndReturnsOrder() throws Exception {
        // 1. Stub the Product Service response for the initial creation
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        // 2. Create an initial order to obtain its generated ID
        OrderItemDTO initialItem = new OrderItemDTO(1L, 1);
        OrderRequestDTO initialRequest = new OrderRequestDTO(List.of(initialItem));

        String responseString = mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initialRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long orderId = objectMapper.readTree(responseString).get("orderId").asLong();

        // 3. Stub the Product Service response for the update (if pricing/details are fetched again)
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        // 4. Prepare the update payload (e.g., changing quantity to 3)
        OrderItemDTO updatedItem = new OrderItemDTO(1L, 3);
        OrderRequestDTO updateRequest = new OrderRequestDTO(List.of(updatedItem));

        // 5. Perform PUT request
        mockMvc.perform(put("/api/orders/{id}", orderId)
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                // 6. Assert response reflects updated quantity and calculated price
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId))
                .andExpect(jsonPath("$.totalPrice").value(3600.00)) // 1200.00 * 3
                .andExpect(jsonPath("$.items[0].quantity").value(3));
    }

    @Test
    void whenDeleteOrder_thenSuccessfullyDeletesOrder() throws Exception {
        // 1. Stub the Product Service response for creation
        wireMockServer.stubFor(
                com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        // 2. Create an initial order to get its ID
        OrderItemDTO itemRequest = new OrderItemDTO(1L, 1);
        OrderRequestDTO orderRequest = new OrderRequestDTO(List.of(itemRequest));

        String responseString = mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long orderId = objectMapper.readTree(responseString).get("orderId").asLong();


        // 3. Perform DELETE request
        mockMvc.perform(delete("/api/orders/{id}", orderId)
                        .header("X-Auth-Username", USER_ID))
                .andExpect(status().isNoContent());

        // 5. Verify the order is gone by fetching user orders and confirming empty state
        mockMvc.perform(get("/api/orders")
                        .header("X-Auth-Username", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void getOrdersByUsername() throws Exception {
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        OrderItemDTO itemRequest = new OrderItemDTO(1L, 2);
        OrderRequestDTO orderRequest = new OrderRequestDTO(List.of(itemRequest));

        mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/orders")
                        .param("username", USER_ID)
                        .header("X-Auth-Username", USER_ID))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)));
    }

    @Test
    void headerAndParamUsernamesDontMatch() throws Exception {
        wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                .withHeader("X-Auth-Username", equalTo(USER_ID))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

        OrderItemDTO itemRequest = new OrderItemDTO(1L, 2);
        OrderRequestDTO orderRequest = new OrderRequestDTO(List.of(itemRequest));

        mockMvc.perform(post("/api/orders")
                        .header("X-Auth-Username", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderRequest)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/orders")
                        .param("username", "wrongParam")
                        .header("X-Auth-Username", USER_ID))
                .andExpect(status().isConflict());
    }

    @Test
    void getOrders_doesNotLeakOtherUsersOrders() throws Exception {
        String otherUser = generateRandomUUID();

        for (String user : List.of(USER_ID, otherUser)) {
            wireMockServer.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/api/products/1"))
                    .withHeader("X-Auth-Username", equalTo(user))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                            .withBody("{\"productId\": 1, \"name\": \"Laptop\", \"price\": 1200.00}")));

            mockMvc.perform(post("/api/orders")
                            .header("X-Auth-Username", user)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new OrderRequestDTO(List.of(new OrderItemDTO(1L, 1))))))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/orders").header("X-Auth-Username", USER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].username").value(USER_ID));
    }
}