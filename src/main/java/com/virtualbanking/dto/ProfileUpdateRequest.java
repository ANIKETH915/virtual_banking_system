package com.virtualbanking.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProfileUpdateRequest {
    private String field;
    private String newValue;
    private String email;
    private String phone;
    private String gender;
    private String password;

    public ProfileUpdateRequest(String field, String newValue) {
        this.field = field;
        this.newValue = newValue;
    }
}

