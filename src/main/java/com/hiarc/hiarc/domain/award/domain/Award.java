package com.hiarc.hiarc.domain.award.domain;

import com.hiarc.hiarc.domain.user.domain.User;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Award {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "award_id")
    private Long id;

    private LocalDate date;

    private String name;

    private String rank;

    private String studentName;

    @Enumerated(EnumType.STRING)
    private AwardType awardType;

    @ManyToOne(fetch = FetchType.LAZY)
    private User user;
}
