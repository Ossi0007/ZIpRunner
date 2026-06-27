package com.ziprun.controller;

import com.ziprun.domain.Order;
import com.ziprun.domain.ReassignmentSuggestion;
import com.ziprun.dto.OrderCreateRequest;
import com.ziprun.service.OrderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    private final OrderService orderService;
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool();

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<Order> createOrder(@Valid @RequestBody OrderCreateRequest request) {
        return ResponseEntity.ok(orderService.createOrder(request));
    }

    @GetMapping
    public ResponseEntity<List<Order>> getOrders(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(orderService.getOrders(status));
    }

    @PostMapping("/{id}/suggest")
    public ResponseEntity<ReassignmentSuggestion> suggestReassignment(@PathVariable String id) {
        return ResponseEntity.ok(orderService.suggestReassignment(id));
    }

    // Supporting BOTH GET (required by HTML5 EventSource in browser) and POST (for cURL testing)
    @RequestMapping(value = "/{id}/suggest/stream", method = {RequestMethod.GET, RequestMethod.POST}, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter suggestReassignmentStream(@PathVariable String id) {
        logger.info("[OrderController] Received SSE Streaming request for Order ID: {}", id);
        // Set timeout to 3 minutes (180,000ms) to prevent Tomcat AsyncRequestTimeoutException during long LLM cold starts
        SseEmitter emitter = new SseEmitter(180000L);

        emitter.onTimeout(() -> {
            logger.warn("[OrderController] SSE Emitter timed out for Order ID: {}", id);
            emitter.complete();
        });

        emitter.onError(err -> {
            logger.error("[OrderController] SSE Emitter error for Order ID: {}. Error: {}", id, err.getMessage(), err);
            emitter.complete();
        });

        sseExecutor.execute(() -> {
            try {
                logger.info("[OrderController - SSE Thread] Initializing event stream for Order: {}", id);
                emitter.send(SseEmitter.event().name("START").data("AI Advisor initializing reasoning for Order: " + id));
                Thread.sleep(500);

                ReassignmentSuggestion suggestion = orderService.suggestReassignment(id);
                String reasoning = suggestion.getReasoning();

                logger.info("[OrderController - SSE Thread] Reassignment suggestion generated. Streaming tokens to frontend...");
                // Simulate token-by-token streaming of the reasoning text
                String[] words = reasoning.split(" ");
                for (String word : words) {
                    emitter.send(SseEmitter.event().name("TOKEN").data(word + " "));
                    Thread.sleep(80); // Quick delay to visualize AI thinking token-by-token smoothly
                }

                logger.info("[OrderController - SSE Thread] Streaming complete. Sending COMPLETE event with full suggestion payload.");
                emitter.send(SseEmitter.event().name("COMPLETE").data(suggestion));
                emitter.complete();
            } catch (Exception e) {
                logger.error("[OrderController - SSE Thread] Exception during SSE streaming for Order {}: {}", id, e.getMessage());
                try {
                    // Send explicit custom ERROR event directly through the open SSE stream to avoid HttpMessageNotWritableException
                    emitter.send(SseEmitter.event().name("ERROR").data(e.getMessage()));
                    emitter.complete();
                } catch (Exception ex) {
                    logger.error("[OrderController - SSE Thread] Failed to send custom ERROR event: {}", ex.getMessage());
                    emitter.completeWithError(ex);
                }
            }
        });

        return emitter;
    }

    // Clean Exception Handler for synchronous REST requests (e.g., POST /suggest)
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalStateException(IllegalStateException ex) {
        logger.error("[OrderController] Error processing request: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }
}
