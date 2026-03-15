package com.classifier.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class S3Detail {
    @JsonProperty("bucket")
    private S3Bucket bucket;

    @JsonProperty("object")
    private S3Object object;
}
