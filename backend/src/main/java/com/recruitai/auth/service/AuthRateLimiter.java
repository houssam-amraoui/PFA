package com.recruitai.auth.service;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.common.exception.ApiException;
import java.time.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class AuthRateLimiter {
    private record Window(Instant started,int count) {}
    private final ConcurrentHashMap<String,Window> windows=new ConcurrentHashMap<>();
    private final AuthProperties properties; private final Clock clock;
    public AuthRateLimiter(AuthProperties properties,Clock clock){this.properties=properties;this.clock=clock;}
    public void login(String key){acquire("login:"+key,properties.loginRateLimit());}
    public void recovery(String key){acquire("recovery:"+key,properties.recoveryRateLimit());}
    private void acquire(String key,int maximum){
        Instant now=clock.instant(); Instant cutoff=now.minus(properties.rateLimitWindow());
        Window updated=windows.compute(key,(ignored,current)->current==null||!current.started().isAfter(cutoff)
                ?new Window(now,1):new Window(current.started(),current.count()+1));
        if(updated.count()>maximum){
            long remaining=Math.max(1,Duration.between(now,updated.started().plus(properties.rateLimitWindow())).toSeconds());
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"RATE_LIMITED","Too many requests. Try again later.",(int)Math.min(remaining,Integer.MAX_VALUE));
        }
        if(windows.size()>10000) windows.entrySet().removeIf(e->!e.getValue().started().isAfter(cutoff));
    }
}
