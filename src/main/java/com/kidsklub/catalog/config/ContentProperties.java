package com.kidsklub.catalog.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "kidsklub.content")
public class ContentProperties {

    private List<String> blockedTerms = new ArrayList<>();

    public List<String> getBlockedTerms() {
        return blockedTerms;
    }

    public void setBlockedTerms(List<String> blockedTerms) {
        this.blockedTerms = blockedTerms != null ? blockedTerms : new ArrayList<>();
    }
}