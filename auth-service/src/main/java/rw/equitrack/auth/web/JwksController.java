package rw.equitrack.auth.web;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.auth.security.RsaKeyManager;

import java.util.Map;

@RestController
public class JwksController {

	private final RsaKeyManager keys;

	public JwksController(RsaKeyManager keys) {
		this.keys = keys;
	}

	@GetMapping(value = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
	public Map<String, Object> jwks() {
		return keys.getPublicJwkSet().toJSONObject();
	}
}
