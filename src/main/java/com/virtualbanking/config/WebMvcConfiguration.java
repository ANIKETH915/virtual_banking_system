package com.virtualbanking.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfiguration implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/dashboard").setViewName("forward:/dashboard.html");
        registry.addViewController("/accounts").setViewName("forward:/account.html");
        registry.addViewController("/account").setViewName("forward:/account.html");
        registry.addViewController("/deposit-withdraw").setViewName("forward:/deposit.html");
        registry.addViewController("/deposit").setViewName("forward:/deposit.html");
        registry.addViewController("/withdraw").setViewName("forward:/deposit.html?tab=withdraw");
        registry.addViewController("/send-money").setViewName("forward:/transfer.html");
        registry.addViewController("/transfer").setViewName("forward:/transfer.html");
        registry.addViewController("/transaction-history").setViewName("forward:/passbook.html");
        registry.addViewController("/passbook").setViewName("forward:/passbook.html");
        registry.addViewController("/cards").setViewName("forward:/cards.html");
        registry.addViewController("/security").setViewName("forward:/security.html");
        registry.addViewController("/settings").setViewName("forward:/profile.html");
        registry.addViewController("/profile").setViewName("forward:/profile.html");
    }
}
