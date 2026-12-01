package com.jobSifarish.configuration.swagger;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class SwaggerRedirectController {

    @GetMapping("/admin/swagger")
    public String adminSwagger() {
        return "redirect:/swagger-ui/index.html?url=/v3/api-docs/admin";
    }
}
