package rw.equitrack.depreciation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DepreciationEngineApplication {

	public static void main(String[] args) {
		SpringApplication.run(DepreciationEngineApplication.class, args);
	}

}
