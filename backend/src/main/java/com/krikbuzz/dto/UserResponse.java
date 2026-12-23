package com.krikbuzz.dto;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;

public record UserResponse(Long id, String name, String email, Role role) {
	public static UserResponse fromEntity(User user) {
		return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
	}
}
