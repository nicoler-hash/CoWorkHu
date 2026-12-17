package com.coworkhub.persistence.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "membership_plans")
public class MembershipPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false)
    private Integer includedHoursPerMonth;

    /** Percentage between 0 and 100 applied to the hourly rate of overage hours. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal overageDiscount;

    @Column(nullable = false)
    private Integer maxActiveBookings;

    @OneToMany(mappedBy = "plan")
    private List<Member> members = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getIncludedHoursPerMonth() { return includedHoursPerMonth; }
    public void setIncludedHoursPerMonth(Integer includedHoursPerMonth) { this.includedHoursPerMonth = includedHoursPerMonth; }
    public BigDecimal getOverageDiscount() { return overageDiscount; }
    public void setOverageDiscount(BigDecimal overageDiscount) { this.overageDiscount = overageDiscount; }
    public Integer getMaxActiveBookings() { return maxActiveBookings; }
    public void setMaxActiveBookings(Integer maxActiveBookings) { this.maxActiveBookings = maxActiveBookings; }
    public List<Member> getMembers() { return members; }
}
