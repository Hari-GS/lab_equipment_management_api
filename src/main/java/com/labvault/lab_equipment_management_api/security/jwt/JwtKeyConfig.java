package com.labvault.lab_equipment_management_api.security.jwt;

import java.io.InputStream;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtKeyConfig {

    @Bean
    RSAKey jwtRsaKey(JwtProperties properties) throws Exception {
        RSAPrivateKey privateKey = readPrivateKey(properties);
        RSAPublicKey publicKey = readPublicKey(properties);

        if (!privateKey.getModulus().equals(publicKey.getModulus())) {
            throw new IllegalStateException(
                    "Configured JWT private and public keys do not match.");
        }

        return new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID("labvault-rsa-1")
                .build();
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey jwtRsaKey) {
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(jwtRsaKey));

        return new NimbusJwtEncoder(jwkSource);
    }

    @Bean
    JwtDecoder jwtDecoder(
            RSAKey jwtRsaKey,
            JwtProperties properties) throws JOSEException {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey(jwtRsaKey.toRSAPublicKey())
                .signatureAlgorithm(
                        org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256)
                .build();

        decoder.setJwtValidator(
                org.springframework.security.oauth2.jwt.JwtValidators
                        .createDefaultWithIssuer(properties.issuer()));

        return decoder;
    }

    private RSAPrivateKey readPrivateKey(JwtProperties properties) throws Exception {
        String pem = readPem(properties.privateKeyLocation().getInputStream());
        byte[] der = Base64.getDecoder().decode(pem);

        return (RSAPrivateKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private RSAPublicKey readPublicKey(JwtProperties properties) throws Exception {
        String pem = readPem(properties.publicKeyLocation().getInputStream());
        byte[] der = Base64.getDecoder().decode(pem);

        return (RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(der));
    }

    private String readPem(InputStream inputStream) throws Exception {
        try (inputStream) {
            String content = new String(
                    inputStream.readAllBytes(),
                    java.nio.charset.StandardCharsets.US_ASCII);

            return content
                    .replaceAll("-----BEGIN [^-]+-----", "")
                    .replaceAll("-----END [^-]+-----", "")
                    .replaceAll("\\s", "");
        }
    }
}