package com.ishika.payments.repo;

import com.ishika.payments.entity.Account;
import com.ishika.payments.entity.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    Optional<Account> findByEmail(String email);

    Optional<Account> findByAccountHolder(String accountHolder);

    List<Account> findByStatus(AccountStatus status);

    List<Account> findByBankName(String bankName);
}
