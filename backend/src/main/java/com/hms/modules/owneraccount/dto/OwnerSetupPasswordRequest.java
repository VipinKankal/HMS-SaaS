package com.hms.modules.owneraccount.dto;

public record OwnerSetupPasswordRequest(String token, String email, String password,
                                        String firstName, String lastName) {}
