package com.hms.modules.adminsetup.dto;

public record AdminSetupPasswordRequest(String token, String email, String password,
                                        String firstName, String lastName) {}
