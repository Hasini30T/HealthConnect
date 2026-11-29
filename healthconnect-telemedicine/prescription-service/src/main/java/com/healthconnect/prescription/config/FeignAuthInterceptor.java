package com.healthconnect.prescription.config;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Copies the caller's JWT into every Feign request so the next service can authenticate it too. */
@Component
public class FeignAuthInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            String header = servletAttrs.getRequest().getHeader("Authorization");
            if (header != null) {
                template.header("Authorization", header);
            }
        }
    }
}
