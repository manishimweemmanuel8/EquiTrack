package rw.equitrack.assetcore.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.assetcore.sync.SyncDtos.RegisterDeviceRequest;
import rw.equitrack.assetcore.sync.SyncDtos.RegisterDeviceResponse;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPullResponse;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushRequest;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushResponse;
import rw.equitrack.assetcore.sync.SyncService;

@RestController
@RequestMapping("/sync")
public class SyncController {

	private final SyncService sync;

	public SyncController(SyncService sync) {
		this.sync = sync;
	}

	@PostMapping("/devices")
	public ResponseEntity<RegisterDeviceResponse> register(@RequestBody(required = false) RegisterDeviceRequest req) {
		return ResponseEntity.status(HttpStatus.CREATED).body(sync.registerDevice(req, null));
	}

	@PostMapping("/push")
	public SyncPushResponse push(@RequestBody SyncPushRequest req) {
		return sync.push(req, null);
	}

	@GetMapping("/pull")
	public SyncPullResponse pull(@RequestParam(defaultValue = "0") long since,
	                             @RequestParam(defaultValue = "200") int limit) {
		return sync.pull(since, limit);
	}

}
