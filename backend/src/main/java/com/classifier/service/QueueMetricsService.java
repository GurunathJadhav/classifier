package com.classifier.service;

import com.classifier.dto.QueueStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class QueueMetricsService {

    private final SqsClient sqsClient;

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

    public List<QueueStatus> snapshot() {
        List<QueueStatus> queues = new ArrayList<>();
        queues.add(readQueue("document-intake", intakeQueueUrl));
        queues.add(readQueue("document-classification", classificationQueueUrl));
        queues.add(readQueue("ai-processing", aiQueueUrl));
        queues.add(readQueue("human-review", humanQueueUrl));
        queues.add(readQueue("exception", exceptionQueueUrl));
        return queues;
    }

    private QueueStatus readQueue(String queueName, String queueUrl) {
        if (!awsEnabled || queueUrl == null || queueUrl.isBlank()) {
            return new QueueStatus(queueName, 0, 0);
        }

        Map<QueueAttributeName, String> attributes = sqsClient.getQueueAttributes(GetQueueAttributesRequest.builder()
            .queueUrl(queueUrl)
            .attributeNames(
                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE
            )
            .build()).attributes();

        long visible = Long.parseLong(attributes.getOrDefault(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES, "0"));
        long inFlight = Long.parseLong(
            attributes.getOrDefault(QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE, "0")
        );
        return new QueueStatus(queueName, visible, inFlight);
    }
}
