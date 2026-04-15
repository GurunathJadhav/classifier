package com.classifier.test;

import com.classifier.service.FieldParserService;
import com.classifier.dto.ExtractedFields;

public class TestParser {
    public static void main(String[] args) {
        String text = "SPOKEN_KEY: J571K2\nCOVERAGE_ID: 801235023\n801235023\nREIMBURSEMENT CLAIM FORM\nJ571K2\nTO BE FILLED BY THE INSURED";
        FieldParserService service = new FieldParserService();
        ExtractedFields fb = service.parse(text);
        System.out.println("SpokenKey: " + fb.spokenKey());
        System.out.println("Coverage: " + fb.coverageId());
    }
}
