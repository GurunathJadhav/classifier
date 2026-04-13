package com.classifier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class SqsPollingService {

    private final SqsClient sqsClient;
    private final IntakeQueueMessageHandler intakeQueueMessageHandler;
    private final ClassificationQueueMessageHandler classificationQueueMessageHandler;
    private final AiQueueMessageHandler aiQueueMessageHandler;
    private final HumanQueueMessageHandler humanQueueMessageHandler;
    private final ExceptionQueueMessageHandler exceptionQueueMessageHandler;

    @Value("${app.aws.enabled:false}")
    private boolean awsEnabled;

    @Value("${aws.sqs.intakeQueueUrl:}")
    private String intakeQueueUrl;

    @Value("${aws.sqs.classificationQueueUrl:}")
    private String classificationQueueUrl;

    @Value("${aws.sqs.aiQueueUrl:}")
    private String aiQueueUrl;

    @Value("${aws.sqs.humanQueueUrl:}")
    private String humanQueueUrl;

    @Value("${aws.sqs.exceptionQueueUrl:}")
    private String exceptionQueueUrl;

    @Value("${aws.sqs.waitTimeSeconds:20}")
    private int waitTimeSeconds;

    @Value("${aws.sqs.visibilityTimeoutSeconds:120}")
    private int visibilityTimeoutSeconds;

    @Value("${aws.sqs.maxMessages:10}")
    private int maxMessages;

    @Scheduled(
        initialDelayString = "${app.sqs.initialDelayMs:5000}",
        fixedDelayString = "${app.sqs.intakePollDelayMs:1000}"
    )
    public void pollIntakeQueue() {
        pollQueue("document-intake", intakeQueueUrl, message -> intakeQueueMessageHandler.handle(message.body()));
    }

    @Scheduled(
        initialDelayString = "${app.sqs.initialDelayMs:5000}",
        fixedDelayString = "${app.sqs.classificationPollDelayMs:1000}"
    )
    public void pollClassificationQueue() {
        pollQueue(
            "document-classification",
            classificationQueueUrl,
            message -> classificationQueueMessageHandler.handle(message.body())
        );
    }

    @Scheduled(
        initialDelayString = "${app.sqs.initialDelayMs:5000}",
        fixedDelayString = "${app.sqs.aiPollDelayMs:1000}"
    )
    public void pollAiQueue() {
        pollQueue("ai-processing", aiQueueUrl, message -> aiQueueMessageHandler.handle(message.body()));
    }

    @Scheduled(
        initialDelayString = "${app.sqs.initialDelayMs:5000}",
        fixedDelayString = "${app.sqs.humanPollDelayMs:1000}"
    )
    public void pollHumanQueue() {
        pollQueue("human-review", humanQueueUrl, message -> humanQueueMessageHandler.handle(message.body()));
    }

    @Scheduled(
        initialDelayString = "${app.sqs.initialDelayMs:5000}",
        fixedDelayString = "${app.sqs.exceptionPollDelayMs:1000}"
    )
    public void pollExceptionQueue() {
        pollQueue("exception", exceptionQueueUrl, message -> exceptionQueueMessageHandler.handle(message.body()));
    }

    private void pollQueue(String queueName, String queueUrl, QueueHandler handler) {
        if (!awsEnabled || queueUrl == null || queueUrl.isBlank()) {
            return;
        }

        try {
            var response = sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .waitTimeSeconds(waitTimeSeconds)
                .visibilityTimeout(visibilityTimeoutSeconds)
                .maxNumberOfMessages(Math.max(1, Math.min(10, maxMessages)))
                .build());

            for (Message message : response.messages()) {
                try {
                    handler.handle(message);
                    sqsClient.deleteMessage(DeleteMessageRequest.builder()
                        .queueUrl(queueUrl)
                        .receiptHandle(message.receiptHandle())
                        .build());
                } catch (Exception e) {
                    log.error("Failed to process {} queue message {}", queueName, message.messageId(), e);
                }
            }
        } catch (Exception e) {
            log.error("Failed to poll {} queue", queueName, e);
        }
    }

    @FunctionalInterface
    private interface QueueHandler {
        void handle(Message message) throws Exception;
    }
}
