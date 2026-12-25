package org.gamifiedplatform.service;

import lombok.RequiredArgsConstructor;
import org.gamifiedplatform.dto.EquipItemRequest;
import org.gamifiedplatform.entity.ShopItem;
import org.gamifiedplatform.entity.Student;
import org.gamifiedplatform.entity.StudentInventory;
import org.gamifiedplatform.repository.ShopItemRepository;
import org.gamifiedplatform.repository.StudentInventoryRepository;
import org.gamifiedplatform.repository.StudentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final ShopItemRepository shopItemRepo;
    private final StudentInventoryRepository inventoryRepo;
    private final StudentRepository studentRepo;
    private final NotificationService notificationService;

    public List<ShopItem> getAllShopItems() {
        List<ShopItem> items = shopItemRepo.findAll();
        if (items.isEmpty()) {
            initDefaultShopCatalog();
            items = shopItemRepo.findAll();
        }
        return items;
    }

    public List<Map<String, Object>> getShopCatalogForStudent(Student student) {
        List<ShopItem> allItems = getAllShopItems();
        List<StudentInventory> inventory = inventoryRepo.findByStudent_StudentId(student.getStudentId());

        Map<Long, StudentInventory> ownedMap = inventory.stream()
                .collect(Collectors.toMap(i -> i.getItem().getItemId(), i -> i, (existing, duplicate) -> existing));

        List<Map<String, Object>> result = new ArrayList<>();
        for (ShopItem item : allItems) {
            boolean owned = item.getIsDefault() || ownedMap.containsKey(item.getItemId());
            boolean equipped = false;

            if (item.getCategory().equalsIgnoreCase("AVATAR")) {
                equipped = item.getAssetValue().equalsIgnoreCase(student.getAvatar());
            } else if (item.getCategory().equalsIgnoreCase("THEME")) {
                equipped = item.getAssetValue().equalsIgnoreCase(student.getTheme());
            } else if (item.getCategory().equalsIgnoreCase("FRAME")) {
                equipped = item.getAssetValue().equalsIgnoreCase(student.getProfileFrame());
            } else if (ownedMap.containsKey(item.getItemId())) {
                equipped = ownedMap.get(item.getItemId()).getIsEquipped();
            }

            Map<String, Object> map = new LinkedHashMap<>();
            map.put("itemId", item.getItemId());
            map.put("itemCode", item.getItemCode());
            map.put("name", item.getName());
            map.put("description", item.getDescription() != null ? item.getDescription() : "");
            map.put("category", item.getCategory());
            map.put("priceCoins", item.getPriceCoins());
            map.put("assetValue", item.getAssetValue());
            map.put("icon", item.getIcon());
            map.put("isDefault", item.getIsDefault());
            map.put("isOwned", owned);
            map.put("isEquipped", equipped);
            result.add(map);
        }
        return result;
    }

    @Transactional
    public Student purchaseItem(Student student, Long itemId) {
        ShopItem item = shopItemRepo.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Shop item not found"));

        if (item.getIsDefault() || inventoryRepo.existsByStudent_StudentIdAndItem_ItemId(student.getStudentId(), itemId)) {
            throw new RuntimeException("Item is already unlocked");
        }

        int availableCoins = student.getCoins() != null ? student.getCoins() : 0;
        int price = item.getPriceCoins() != null ? item.getPriceCoins() : 0;
        if (availableCoins < price) {
            throw new RuntimeException("Insufficient coins. Earn more coins by completing quizzes and games!");
        }

        student.setCoins(availableCoins - price);
        Student savedStudent = studentRepo.save(student);

        inventoryRepo.save(StudentInventory.builder()
                .student(savedStudent)
                .item(item)
                .isEquipped(false)
                .purchasedAt(LocalDateTime.now())
                .build());

        notificationService.send(
                student.getEmail(),
                "STUDENT",
                "🛍️ Shop Purchase Unlocked!",
                "You unlocked '" + item.getName() + "' for " + item.getPriceCoins() + " Coins!",
                "SHOP_PURCHASE",
                "/student/rewards"
        );

        return savedStudent;
    }

    @Transactional
    public Student equipItem(Student student, EquipItemRequest req) {
        ShopItem item = shopItemRepo.findById(req.getItemId())
                .orElseThrow(() -> new RuntimeException("Item not found"));

        boolean owned = item.getIsDefault() || inventoryRepo.existsByStudent_StudentIdAndItem_ItemId(student.getStudentId(), item.getItemId());
        if (!owned) {
            throw new RuntimeException("You must unlock this item before equipping it");
        }

        // Un-equip previous item in category in inventory table
        inventoryRepo.findByStudent_StudentIdAndItem_CategoryAndIsEquippedTrue(student.getStudentId(), item.getCategory())
                .ifPresent(prev -> {
                    prev.setIsEquipped(false);
                    inventoryRepo.save(prev);
                });

        inventoryRepo.findByStudent_StudentIdAndItem_ItemId(student.getStudentId(), item.getItemId())
                .ifPresent(curr -> {
                    curr.setIsEquipped(true);
                    inventoryRepo.save(curr);
                });

        // Update student profile directly
        if ("AVATAR".equalsIgnoreCase(item.getCategory())) {
            student.setAvatar(item.getAssetValue());
        } else if ("THEME".equalsIgnoreCase(item.getCategory())) {
            student.setTheme(item.getAssetValue());
        } else if ("FRAME".equalsIgnoreCase(item.getCategory())) {
            student.setProfileFrame(item.getAssetValue());
        }

        return studentRepo.save(student);
    }

    private void initDefaultShopCatalog() {
        // Avatars
        shopItemRepo.save(ShopItem.builder().itemCode("AV_BOY").name("Village Scholar (Boy)").description("Energetic student ready to learn").category("AVATAR").priceCoins(0).assetValue("boy").icon("👦").isDefault(true).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_GIRL").name("Bright Scholar (Girl)").description("Enthusiastic explorer of knowledge").category("AVATAR").priceCoins(0).assetValue("girl").icon("👧").isDefault(true).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_ROBOT").name("Cyber Bot 3000").description("High-tech learning companion").category("AVATAR").priceCoins(50).assetValue("robot").icon("🤖").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_FARMER").name("Green Farmer").description("Master of nature and agriculture").category("AVATAR").priceCoins(60).assetValue("farmer").icon("👨‍🌾").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_DOCTOR").name("Health Hero Doctor").description("Saving lives through science").category("AVATAR").priceCoins(80).assetValue("doctor").icon("👩‍⚕️").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_SCIENTIST").name("Cosmic Scientist").description("Discovering laws of the universe").category("AVATAR").priceCoins(100).assetValue("scientist").icon("🧑‍🔬").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_WIZARD").name("Math Wizard").description("Solving puzzles with magic and logic").category("AVATAR").priceCoins(120).assetValue("wizard").icon("🧙‍♂️").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_LION").name("Brave Lion").description("King of bravery and courage").category("AVATAR").priceCoins(70).assetValue("lion").icon("🦁").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_OWL").name("Wise Owl").description("Knowledgeable guide of the night").category("AVATAR").priceCoins(75).assetValue("owl").icon("🦉").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("AV_PEACOCK").name("Royal Peacock").description("Pride of Indian flora and fauna").category("AVATAR").priceCoins(90).assetValue("peacock").icon("🦚").isDefault(false).build());

        // Themes
        shopItemRepo.save(ShopItem.builder().itemCode("TH_DEFAULT").name("Classic Deep Navy").description("Balanced dark-mode learning theme").category("THEME").priceCoins(0).assetValue("default").icon("🌌").isDefault(true).build());
        shopItemRepo.save(ShopItem.builder().itemCode("TH_EMERALD").name("Emerald Valley").description("Lush rural farm greenery theme").category("THEME").priceCoins(40).assetValue("emerald").icon("🌿").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("TH_SUNSET").name("Sunset Amber").description("Warm radiant harvest glow").category("THEME").priceCoins(60).assetValue("sunset").icon("🌅").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("TH_MIDNIGHT").name("Midnight Ocean").description("Deep sapphire tranquility").category("THEME").priceCoins(80).assetValue("midnight").icon("🌊").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("TH_COSMIC").name("Cosmic Purple").description("Futuristic nebula aesthetic").category("THEME").priceCoins(100).assetValue("cosmic").icon("✨").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("TH_SUNSHINE").name("Rural Sunshine (High Contrast)").description("High contrast sunlight readability").category("THEME").priceCoins(30).assetValue("sunshine").icon("☀️").isDefault(false).build());

        // Profile Frames
        shopItemRepo.save(ShopItem.builder().itemCode("FR_NONE").name("No Frame").description("Clean minimal look").category("FRAME").priceCoins(0).assetValue("none").icon("⭕").isDefault(true).build());
        shopItemRepo.save(ShopItem.builder().itemCode("FR_BRONZE").name("Bronze Ring").description("Marks first learning milestones").category("FRAME").priceCoins(25).assetValue("bronze").icon("🥉").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("FR_SILVER").name("Silver Laurel").description("Awarded to diligent scholars").category("FRAME").priceCoins(50).assetValue("silver").icon("🥈").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("FR_GOLD").name("Golden Crown").description("Gleaming golden royalty border").category("FRAME").priceCoins(100).assetValue("gold").icon("👑").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("FR_DIAMOND").name("Diamond Sparkle").description("Rare shimmering gem frame").category("FRAME").priceCoins(150).assetValue("diamond").icon("💎").isDefault(false).build());
        shopItemRepo.save(ShopItem.builder().itemCode("FR_FLORAL").name("Village Floral Garland").description("Festive traditional floral border").category("FRAME").priceCoins(60).assetValue("floral").icon("🌸").isDefault(false).build());
    }
}
