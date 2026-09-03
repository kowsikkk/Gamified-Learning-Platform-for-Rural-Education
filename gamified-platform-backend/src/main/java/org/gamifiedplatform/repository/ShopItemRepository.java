package org.gamifiedplatform.repository;

import org.gamifiedplatform.entity.ShopItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ShopItemRepository extends JpaRepository<ShopItem, Long> {
    Optional<ShopItem> findByItemCode(String itemCode);
    List<ShopItem> findByCategory(String category);
}
