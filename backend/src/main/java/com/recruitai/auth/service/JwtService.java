package com.recruitai.auth.service;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.user.api.UserAccount;
import java.time.*;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

@Component
public class JwtService {
    private final JwtEncoder encoder; private final JwtDecoder decoder; private final AuthProperties properties; private final Clock clock;
    public JwtService(JwtEncoder encoder,JwtDecoder decoder,AuthProperties properties,Clock clock){this.encoder=encoder;this.decoder=decoder;this.properties=properties;this.clock=clock;}
    public String issue(UserAccount user,UUID sessionId){
        Instant now=clock.instant();
        JwtClaimsSet claims=JwtClaimsSet.builder().issuer(properties.issuer()).audience(java.util.List.of(properties.audience()))
                .issuedAt(now).expiresAt(now.plus(properties.accessTokenLifetime())).subject(user.id().toString())
                .claim("role",user.role().name()).claim("sid",sessionId.toString()).claim("sv",user.securityVersion()).build();
        JwsHeader header=JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header,claims)).getTokenValue();
    }
    public Jwt decode(String token){return decoder.decode(token);}
}
