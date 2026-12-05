package sportspot.catalog.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "sport")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "weight_temp", nullable = false, precision = 4, scale = 3)
    private BigDecimal weightTemp;

    @Column(name = "weight_wind", nullable = false, precision = 4, scale = 3)
    private BigDecimal weightWind;

    @Column(name = "weight_precipitation", nullable = false, precision = 4, scale = 3)
    private BigDecimal weightPrecipitation;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "threshold_config", columnDefinition = "jsonb")
    private String thresholdConfig;
}