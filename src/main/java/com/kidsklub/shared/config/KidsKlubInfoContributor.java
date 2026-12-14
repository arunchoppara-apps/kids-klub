package com.kidsklub.shared.config;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

@Component
public class KidsKlubInfoContributor implements InfoContributor {

    private final KidsKlubProperties properties;

    public KidsKlubInfoContributor(KidsKlubProperties properties) {
        this.properties = properties;
    }

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("nodeRoles", properties.node().roles());
    }
}