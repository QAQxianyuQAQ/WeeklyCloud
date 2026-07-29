package com.QAQxianyuQAQ.www.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(
        @Size(min = 2, max = 30) String name,
        @Email @Size(max = 254) String schoolEmail,
        @Size(max = 200) String bio,
        @Pattern(regexp = "^[1-9][0-9]*$", message = "媒体编号无效") String avatarMediaId
) {}
