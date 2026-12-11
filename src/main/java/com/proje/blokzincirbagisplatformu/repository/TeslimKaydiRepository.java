package com.proje.blokzincirbagisplatformu.repository;

import com.proje.blokzincirbagisplatformu.model.TeslimKaydi;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeslimKaydiRepository extends JpaRepository<TeslimKaydi, Long> {

    List<TeslimKaydi> findByKampanya_IdOrderByOlusturmaTarihiDesc(Long kampanyaId);
}
