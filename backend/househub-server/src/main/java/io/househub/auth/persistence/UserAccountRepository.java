package io.househub.auth.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** Locks the row for the rest of the transaction, so concurrent sign-ins for one account run one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from UserAccount a where lower(a.username) = lower(:username)")
    Optional<UserAccount> findForSignInByUsername(@Param("username") String username);

    boolean existsByAdminTrue();

    /** Whether the member behind an account is still active (family_members.active). */
    @Query(value = "select fm.active from family_members fm where fm.id = :memberId", nativeQuery = true)
    Boolean memberIsActive(@Param("memberId") UUID memberId);
}
