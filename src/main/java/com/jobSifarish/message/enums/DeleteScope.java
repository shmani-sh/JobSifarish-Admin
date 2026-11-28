package com.jobSifarish.message.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Scope for message deletion: ME (delete only for current user) or EVERYONE (delete for both participants)")
public enum DeleteScope {
    ME,
    EVERYONE
}
