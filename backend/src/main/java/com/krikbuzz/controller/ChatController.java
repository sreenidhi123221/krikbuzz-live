package com.krikbuzz.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.krikbuzz.dto.ChatMessageRequest;
import com.krikbuzz.dto.ChatMessageResponse;
import com.krikbuzz.service.ChatService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/matches")
public class ChatController {

	private final ChatService chatService;

	public ChatController(ChatService chatService) {
		this.chatService = chatService;
	}

	@PostMapping("/{id}/chat")
	public ResponseEntity<ChatMessageResponse> sendMessage(
		@PathVariable Long id,
		@Valid @RequestBody ChatMessageRequest request
	) {
		ChatMessageResponse response = chatService.sendMessage(id, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping("/{id}/chat")
	public List<ChatMessageResponse> getHistory(
		@PathVariable Long id,
		@RequestParam(required = false) Integer limit,
		@RequestParam(required = false) Long beforeId
	) {
		return chatService.getHistory(id, limit, beforeId);
	}
}
