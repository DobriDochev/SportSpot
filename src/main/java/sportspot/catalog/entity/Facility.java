package sportspot.catalog.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.DynamicUpdate;
import sportspot.identity.model.AppUser;

import java.time.DayOfWeek;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Entity
@DynamicUpdate
@Table(name = "facility")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Facility {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 300)
    private String address;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(nullable = false)
    private boolean indoor;

    @Column(name = "management_type", nullable = false, length = 20)
    private String managementType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private AppUser owner;

    @Column(length = 100)
    private String surface;

    /** Empty when unspecified; otherwise a missing day means the facility is closed. */
    @ElementCollection
    @CollectionTable(name = "facility_opening_hours", joinColumns = @JoinColumn(name = "facility_id"))
    @MapKeyColumn(name = "day_of_week", length = 9)
    @MapKeyEnumerated(EnumType.STRING)
    @BatchSize(size = 50)
    @Builder.Default
    private Map<DayOfWeek, DailyHours> openingHoursByDay = new HashMap<>();

    @Column(name = "maintenance_status", nullable = false, length = 50)
    @Builder.Default
    private String maintenanceStatus = "ACTIVE";

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "facility_sport",
            joinColumns = @JoinColumn(name = "facility_id"),
            inverseJoinColumns = @JoinColumn(name = "sport_id")
    )
    @Builder.Default
    private Set<Sport> sports = new HashSet<>();

    public String getOpeningHours() {
        return OpeningHours.format(openingHoursByDay);
    }

    public void setOpeningHoursByDay(Map<DayOfWeek, DailyHours> week) {
        openingHoursByDay.clear();
        openingHoursByDay.putAll(week);
    }

    public void addSport(Sport sport) {
        if (sport != null) {
            this.sports.add(sport);
        }
    }

    public void removeSport(Sport sport) {
        if (sport != null) {
            this.sports.remove(sport);
        }
    }

    @Column(columnDefinition = "TEXT")
    private String description;
}
