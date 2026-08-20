package com.rikkei.ragdefensive.controller;

import com.rikkei.ragdefensive.dto.RetrievalResult;
import com.rikkei.ragdefensive.service.RAGRetrievalService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rag")
public class RAGController {

    private final RAGRetrievalService ragRetrievalService;

    public RAGController(RAGRetrievalService ragRetrievalService) {
        this.ragRetrievalService = ragRetrievalService;
    }

    public record QueryRequest(String question) {}

    @PostMapping("/query")
    public RetrievalResult query(@RequestBody QueryRequest request) {
        return ragRetrievalService.query(request.question());
    }
}
