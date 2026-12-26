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

    /** Locks one account row for the rest of the transaction, for checks that count against the account lock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from UserAccount a where a.id = :id")
    Optional<UserAccount> findForUpdateById(@Param("id") UUID id);

    /** The account of a member, if the member has a login. Used to look up a parent's display PIN. */
    Optional<UserAccount> findByMemberId(UUID memberId);

    boolean existsByAdminTrue();

}
