package com.bridgelabz.nps_feedback_backend.security;

/**
 * Supplies the currently authenticated admin user.
 * Provided by the Login/Roles module ({@code AUTH-BE-06}) once integrated;
 * falls back to {@link LocalCurrentUserProvider} in the {@code local} profile.
 */
public interface CurrentUserProvider {

	CurrentUser getCurrentUser();
}
