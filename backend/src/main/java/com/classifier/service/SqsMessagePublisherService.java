package com.classifier.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

/**
 * Publishes messages to SQS queues.
 *
 * <p>FIFO queues (URLs ending in {@code .fifo}) require a {@code MessageGroupId}.
 * Use {@link #publish(String, Object, String)} for FIFO queues, or the single-arg
 * overload for the Standard intake queue.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SqsMessagePublisherService {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;

    /**
     * Publishes to a Standard SQS queue (no MessageGroupId needed).
     * Do NOT use this for FIFO queues — use {@link #publish(String, Object, String)} instead.
     */
    public void publish(String queueUrl, Object payload) {
        if (queueUrl == null || queueUrl.isBlank()) {
            throw new IllegalArgumentException("Queue URL is required");
        }
        if (isFifoQueue(queueUrl)) {
            throw new IllegalStateException(
                "FIFO queue requires a MessageGroupId. Use publish(queueUrl, payload, messageGroupId): " + queueUrl
            );
        }
        doSend(queueUrl, payload, null);
    }

    /**
     * Publishes to a FIFO SQS queue with a required MessageGroupId.
     * Also works for Standard queues (groupId is ignored for Standard).
     */
    public void publish(String queueUrl, Object payload, String messageGroupId) {
        if (queueUrl == null || queueUrl.isBlank()) {
            throw new IllegalArgumentException("Queue URL is required");
        }
        if (isFifoQueue(queueUrl) && (messageGroupId == null || messageGroupId.isBlank())) {
            throw new IllegalArgumentException("MessageGroupId is required for FIFO queue: " + queueUrl);
        }
        doSend(queueUrl, payload, isFifoQueue(queueUrl) ? messageGroupId : null);
    }

    // -----------------------------------------------------------------------

    private void doSend(String queueUrl, Object payload, String messageGroupId) {
        try {
            String messageBody = objectMapper.writeValueAsString(payload);
            SendMessageRequest.Builder builder = SendMessageRequest.builder()
                .queueUrl(queueUrl)
                .messageBody(messageBody);
            if (messageGroupId != null) {
                builder.messageGroupId(messageGroupId);
            }
            sqsClient.sendMessage(builder.build());
            log.debug("Published message to {} (groupId={})", queueUrl, messageGroupId);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to publish message to SQS queue: " + queueUrl, e);
        }
    }

    private static boolean isFifoQueue(String queueUrl) {
        return queueUrl != null && queueUrl.endsWith(".fifo");
    }
}
