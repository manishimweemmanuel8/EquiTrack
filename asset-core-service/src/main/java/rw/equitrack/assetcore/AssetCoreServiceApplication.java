package rw.equitrack.assetcore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AssetCoreServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(AssetCoreServiceApplication.class, args);
	}

}
