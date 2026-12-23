package com.krikbuzz.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.krikbuzz.service.AuthService.DuplicateEmailException;
import com.krikbuzz.service.AuthService.InvalidCredentialsException;
import com.krikbuzz.service.PredictionService.AuthenticationRequiredException;
import com.krikbuzz.service.PredictionService.DuplicatePredictionException;
import com.krikbuzz.service.PredictionService.InvalidPredictionException;
import com.krikbuzz.service.PredictionService.PredictionLockedException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import jakarta.persistence.EntityNotFoundException;

@RestControllerAdvice
public class AuthExceptionHandler {

	@ExceptionHandler(DuplicateEmailException.class)
	public ResponseEntity<Map<String, String>> handleDuplicateEmail(DuplicateEmailException exception) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<Map<String, String>> handleInvalidCredentials(InvalidCredentialsException exception) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException exception) {
		FieldError fieldError = exception.getBindingResult().getFieldErrors().stream()
			.findFirst()
			.orElse(null);
		String message = fieldError == null ? "Request validation failed" : fieldError.getDefaultMessage();
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", message));
	}

	@ExceptionHandler(EntityNotFoundException.class)
	public ResponseEntity<Map<String, String>> handleNotFound(EntityNotFoundException exception) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(AuthenticationRequiredException.class)
	public ResponseEntity<Map<String, String>> handleAuthenticationRequired(
		AuthenticationRequiredException exception
	) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(DuplicatePredictionException.class)
	public ResponseEntity<Map<String, String>> handleDuplicatePrediction(
		DuplicatePredictionException exception
	) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler({InvalidPredictionException.class, PredictionLockedException.class})
	public ResponseEntity<Map<String, String>> handleInvalidPrediction(RuntimeException exception) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
			.body(Map.of("error", exception.getMessage()));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<Map<String, String>> handleUnreadableJson(HttpMessageNotReadableException exception) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
			.body(Map.of("error", "Invalid request JSON"));
	}
}
