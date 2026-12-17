package com.coworkhub.persistence.repository;

import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    @Override
    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findAll();

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByStatus(MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByFullNameContainingIgnoreCase(String name);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    List<Member> findByFullNameContainingIgnoreCaseAndStatus(String name, MemberStatus status);

    @EntityGraph(attributePaths = {"plan", "userAccount"})
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findDetailedById(@Param("id") Long id);

    Optional<Member> findByUserAccountId(Long userAccountId);

    boolean existsByDocumentNumber(String documentNumber);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByPlanId(Long planId);
}
