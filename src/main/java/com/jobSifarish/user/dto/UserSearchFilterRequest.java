package com.jobSifarish.user.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class UserSearchFilterRequest {

    @Schema(description = "Single search field matching any column (name, job title, email, bio, city, state, company, skill, college)", example = "Java")
    @JsonAlias({"query", "search", "keyword"})
    private String searchKey;

    @Schema(description = "Advance filter: specific cities or locations", example = "[\"Noida\", \"Bangalore\"]")
    @JsonAlias({"cities", "city"})
    private List<String> locations;

    @Schema(description = "Advance filter: one or more technical/functional skills", example = "[\"Java\", \"Spring Boot\"]")
    @JsonAlias({"skill"})
    private List<String> skills;

    @Schema(description = "Advance filter: one or more companies", example = "[\"Google\", \"Microsoft\"]")
    @JsonAlias({"company"})
    private List<String> companies;

    @Schema(description = "Advance filter: one or more universities/colleges", example = "[\"IIT Delhi\"]")
    @JsonAlias({"education", "colleges"})
    private List<String> educations;

    @Schema(description = "Advance filter: mentors available for 1-on-1 live consultation", example = "true")
    @JsonAlias({"isOpenForLiveSession"})
    private Boolean availableForSession;

    public Boolean getIsOpenForLiveSession() {
        return availableForSession;
    }

    public void setIsOpenForLiveSession(Boolean isOpenForLiveSession) {
        this.availableForSession = isOpenForLiveSession;
    }
}
