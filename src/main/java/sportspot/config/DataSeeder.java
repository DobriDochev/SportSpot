package sportspot.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.Sport;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.repository.AppUserRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Component
@Profile("demo")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final SportRepository sportRepository;
    private final FacilityRepository facilityRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            SportRepository sportRepository,
            FacilityRepository facilityRepository,
            AppUserRepository appUserRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.sportRepository = sportRepository;
        this.facilityRepository = facilityRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedUsers();
        Map<String, Sport> sportsByName = seedSports();
        seedFacilities(sportsByName);
        linkManagedFacilitiesToDemoOwner();
    }

    private static final String DEMO_OWNER_EMAIL = "owner@sportspot.bg";

    private void seedUsers() {
        List<AppUser> users = List.of(
                AppUser.builder()
                        .email("player@sportspot.bg")
                        .passwordHash(passwordEncoder.encode("Player123!"))
                        .displayName("Иван Играча")
                        .role(Role.PLAYER)
                        .active(true)
                        .build(),
                AppUser.builder()
                        .email(DEMO_OWNER_EMAIL)
                        .passwordHash(passwordEncoder.encode("Owner123!"))
                        .displayName("Петър Собственик")
                        .role(Role.OWNER)
                        .active(true)
                        .build(),
                AppUser.builder()
                        .email("admin@sportspot.bg")
                        .passwordHash(passwordEncoder.encode("Admin123!"))
                        .displayName("Администратор SportSpot")
                        .role(Role.ADMIN)
                        .active(true)
                        .build()
        );

        int inserted = 0;
        for (AppUser user : users) {
            if (!appUserRepository.existsByEmail(user.getEmail())) {
                appUserRepository.save(user);
                inserted++;
            }
        }

        log.info("Users seeding finished: {} added, {} total.", inserted, appUserRepository.count());
    }

    private Map<String, Sport> seedSports() {
        List<Sport> sports = List.of(
                Sport.builder()
                        .code("TABLE_TENNIS")
                        .name("Table Tennis")
                        .weightTemp(BigDecimal.valueOf(0.200))
                        .weightWind(BigDecimal.valueOf(0.500))
                        .weightPrecipitation(BigDecimal.valueOf(0.300))
                        .build(),
                Sport.builder()
                        .code("MINI_FOOTBALL")
                        .name("Mini Football")
                        .weightTemp(BigDecimal.valueOf(0.300))
                        .weightWind(BigDecimal.valueOf(0.200))
                        .weightPrecipitation(BigDecimal.valueOf(0.500))
                        .build(),
                Sport.builder()
                        .code("BASKETBALL")
                        .name("Basketball")
                        .weightTemp(BigDecimal.valueOf(0.300))
                        .weightWind(BigDecimal.valueOf(0.300))
                        .weightPrecipitation(BigDecimal.valueOf(0.400))
                        .build()
        );

        Map<String, Sport> result = new HashMap<>();
        int inserted = 0;

        for (Sport sport : sports) {
            Sport existing = sportRepository.findByCode(sport.getCode())
                    .orElseGet(() -> sportRepository.findByName(sport.getName()).orElse(null));
            if (existing == null) {
                existing = sportRepository.save(sport);
                inserted++;
            }
            result.put(existing.getName(), existing);
        }

        log.info("Sports seeding finished: {} added, {} total.", inserted, result.size());
        return result;
    }

    private void seedFacilities(Map<String, Sport> sportsByName) {
        Sport tableTennis = sportsByName.get("Table Tennis");
        Sport miniFootball = sportsByName.get("Mini Football");
        Sport basketball = sportsByName.get("Basketball");

        List<Facility> facilities = List.of(
                Facility.builder()
                        .name("Борисовата градина — Маси за тенис на маса (открито)")
                        .address("Борисовата градина, гр. София")
                        .latitude(42.685422)
                        .longitude(23.3389)
                        .indoor(false)
                        .managementType("PUBLIC")
                        .surface("Concrete")
                        .sports(new HashSet<>(List.of(tableTennis)))
                        .build(),
                Facility.builder()
                        .name("Спортен център Диана — Зала тенис на маса (закрито)")
                        .address("ул. „Тинтява“ 29, ж.к. Дианабад, гр. София")
                        .latitude(42.6687)
                        .longitude(23.3478)
                        .indoor(true)
                        .managementType("MANAGED")
                        .surface("Wood")
                        .sports(new HashSet<>(List.of(tableTennis)))
                        .build(),
                Facility.builder()
                        .name("Спортен комплекс Младост — Игрище мини футбол (открито)")
                        .address("бул. „Александър Малинов“, ж.к. Младост, гр. София")
                        .latitude(42.6558)
                        .longitude(23.3794)
                        .indoor(false)
                        .managementType("PUBLIC")
                        .surface("Artificial turf")
                        .sports(new HashSet<>(List.of(miniFootball)))
                        .build(),
                Facility.builder()
                        .name("Зона Б-5 — Закрит манеж за мини футбол")
                        .address("ул. „Българска морава“ № 2, ж.к. Зона Б-5, 1303 гр. София")
                        .latitude(42.694295)
                        .longitude(23.304682)
                        .indoor(true)
                        .managementType("MANAGED")
                        .surface("Artificial turf")
                        .sports(new HashSet<>(List.of(miniFootball)))
                        .build(),
                Facility.builder()
                        .name("Южен парк — Открито баскетболно игрище")
                        .address("бул. „Гоце Делчев“, Южен парк, гр. София")
                        .latitude(42.6714)
                        .longitude(23.3082)
                        .indoor(false)
                        .managementType("PUBLIC")
                        .surface("Asphalt")
                        .sports(new HashSet<>(List.of(basketball)))
                        .build(),
                Facility.builder()
                        .name("Зала Триадица — Закрито баскетболно игрище")
                        .address("ул. „Метличина поляна“ № 14, ж.к. Мотописта, 1404 гр. София")
                        .latitude(42.6879)
                        .longitude(23.3176)
                        .indoor(true)
                        .managementType("MANAGED")
                        .surface("Wood")
                        .sports(new HashSet<>(List.of(basketball)))
                        .build()
        );

        int inserted = 0;
        for (Facility facility : facilities) {
            if (!facility.getSports().isEmpty() && !facilityRepository.existsByName(facility.getName())) {
                facilityRepository.save(facility);
                inserted++;
            }
        }

        log.info("Facilities seeding finished: {} added, {} total.", inserted, facilityRepository.count());
    }

    /**
     * Gives every MANAGED facility without an owner to the demo owner, including
     * facilities seeded before this step existed. Facilities that already have
     * an owner are left alone.
     */
    private void linkManagedFacilitiesToDemoOwner() {
        AppUser owner = appUserRepository.findByEmail(DEMO_OWNER_EMAIL).orElse(null);
        if (owner == null) {
            log.warn("Demo owner {} not found; managed facilities were not linked.", DEMO_OWNER_EMAIL);
            return;
        }

        List<Facility> unowned = facilityRepository.findAllByManagementTypeAndOwnerIsNull("MANAGED");
        unowned.forEach(facility -> facility.setOwner(owner));
        facilityRepository.saveAll(unowned);

        log.info("Linked {} managed facilities to {}.", unowned.size(), DEMO_OWNER_EMAIL);
    }
}