package rw.equitrack.auth.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

/**
 * Holds the RSA keypair used to sign EquiTrack JWTs (RS256). In production the
 * PEM blobs are mounted from Vault; if neither is configured an ephemeral key
 * is generated at startup — only acceptable for single-replica dev because the
 * key disappears on restart and is not shared across replicas.
 */
@Component
public class RsaKeyManager {

	private static final Logger log = LoggerFactory.getLogger(RsaKeyManager.class);

	private final RSAKey jwk;

	public RsaKeyManager(JwtProperties props) {
		String kid = (props.keyId() == null || props.keyId().isBlank())
				? UUID.randomUUID().toString()
				: props.keyId();

		KeyPair pair;
		if (notBlank(props.privateKeyPem()) && notBlank(props.publicKeyPem())) {
			try {
				pair = new KeyPair(parsePublic(props.publicKeyPem()), parsePrivate(props.privateKeyPem()));
			} catch (Exception e) {
				throw new IllegalStateException("Failed to parse equitrack.jwt PEM material", e);
			}
		} else {
			log.warn("equitrack.jwt private/public key not configured — generating ephemeral RSA keypair. " +
					"This is only safe for single-replica development.");
			pair = generate();
		}

		this.jwk = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
				.privateKey((RSAPrivateKey) pair.getPrivate())
				.keyID(kid)
				.keyUse(KeyUse.SIGNATURE)
				.build();
	}

	public RSAKey getJwk() {
		return jwk;
	}

	public JWKSet getPublicJwkSet() {
		return new JWKSet(jwk.toPublicJWK());
	}

	private static KeyPair generate() {
		try {
			KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
			gen.initialize(2048);
			return gen.generateKeyPair();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static RSAPublicKey parsePublic(String pem) throws Exception {
		byte[] der = Base64.getDecoder().decode(stripPem(pem));
		return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
	}

	private static RSAPrivateKey parsePrivate(String pem) throws Exception {
		byte[] der = Base64.getDecoder().decode(stripPem(pem));
		return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
	}

	private static String stripPem(String pem) {
		return pem.replaceAll("-----BEGIN [A-Z ]+-----", "")
				.replaceAll("-----END [A-Z ]+-----", "")
				.replaceAll("\\s+", "");
	}

	private static boolean notBlank(String s) {
		return s != null && !s.isBlank();
	}
}
