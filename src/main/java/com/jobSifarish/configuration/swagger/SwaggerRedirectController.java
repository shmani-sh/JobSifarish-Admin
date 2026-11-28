package com.jobSifarish.configuration.swagger;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SwaggerRedirectController {

    @GetMapping("/admin/swagger")
    public String adminSwagger() {
        return "redirect:/swagger-ui/index.html?url=/v3/api-docs/admin";
    }

    @GetMapping("/user/swagger")
    public String userSwagger() {
        return "redirect:/swagger-ui/index.html?url=/v3/api-docs/user";
    }
}
