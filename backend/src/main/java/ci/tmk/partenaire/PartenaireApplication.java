package ci.tmk.partenaire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PartenaireApplication {

    public static void main(String[] args) {
        SpringApplication.run(PartenaireApplication.class, args);
    }
}
