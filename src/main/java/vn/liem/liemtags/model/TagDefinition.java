package vn.liem.liemtags.model;

import java.util.List;

/**
 * Mot dinh nghia tag (bat bien, doc tu tags.yml).
 *
 * <p>{@code priceMoney} va {@code priceScore} co the cung > 0 — nguoi choi
 * chon cach thanh toan. Ca hai = 0 va khong co permission = tag mien phi
 * (chi can 'default' hoac mua 0).</p>
 */
public record TagDefinition(
        String id,
        String display,
        List<String> description,
        String iconMaterial,
        String permission,
        double priceMoney,
        double priceScore,
        boolean isDefault,
        List<StatBonus> bonuses
) {

    /** Mot dong bonus EcoSkills. */
    public record StatBonus(String stat, double amount, String operation) {
        public boolean isMultiply() {
            return "MULTIPLY".equalsIgnoreCase(operation);
        }
    }

    public boolean hasMoneyPrice() {
        return priceMoney > 0;
    }

    public boolean hasScorePrice() {
        return priceScore > 0;
    }

    public boolean isFree() {
        return !hasMoneyPrice() && !hasScorePrice();
    }

    public boolean requiresPermission() {
        return permission != null && !permission.isBlank();
    }

    /** Co bat ky bonus nao khong. */
    public boolean hasBonuses() {
        return bonuses != null && !bonuses.isEmpty();
    }
}
