package net.silvertide.quality_api.stack;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.silvertide.quality_api.QualityAPI;
import net.silvertide.quality_api.api.Qualities;
import net.silvertide.quality_api.api.Traits;
import net.silvertide.quality_api.quality.QualityTooltipName;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public class QualityStackItem extends Item {
    public QualityStackItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        QualityStackContents contents = QualityStacks.contents(stack);
        return contents == null ? super.getName(stack) : contents.hoverName();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        QualityStackContents contents = QualityStacks.contents(stack);
        return contents != null && contents.template().hasFoil();
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        QualityStackContents contents = QualityStacks.contents(stack);
        QualityStackContents.Entry next = QualityStacks.nextOut(stack);
        if (contents == null || next == null) return Optional.empty();
        List<QualityStackContents.Entry> entriesBestFirst = contents.entriesBestFirst();
        List<ItemStack> tierStacksBestFirst = entriesBestFirst.stream().map(entry -> contents.stackOf(entry.tier(), entry.count())).toList();
        return Optional.of(new QualityStackTooltip(tierStacksBestFirst, entriesBestFirst.indexOf(next)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        QualityStackContents contents = QualityStacks.contents(stack);
        if (contents == null) return;
        lines.addAll(Traits.tooltipLines(contents.template()));
        for (QualityStackContents.Entry entry : contents.entriesBestFirst()) {
            lines.add(Component.translatable("quality_api.tooltip.quality_stack.entry", tierName(contents, entry.tier()), entry.count()).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("quality_api.tooltip.quality_stack.total", contents.total(), contents.capacity()).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("quality_api.tooltip.quality_stack.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component tierName(QualityStackContents contents, Optional<ResourceLocation> tier) {
        if (tier.isEmpty()) return Component.translatable("quality_api.tooltip.quality_stack.plain");
        ResourceLocation id = tier.get();
        return Qualities.get(id).map(quality -> QualityTooltipName.of(Qualities.displayName(contents.template(), id), quality)).orElseGet(() -> Component.literal(id.toString()));
    }

    @Override
    public void onDestroyed(ItemEntity itemEntity, DamageSource damageSource) {
        QualityStackContents contents = itemEntity.getItem().remove(QualityAPI.QUALITY_STACK_CONTENTS.get());
        if (contents != null) ItemUtils.onContainerDestroyed(itemEntity, contents.asStacks());
    }

    @Override
    @Nullable
    public FoodProperties getFoodProperties(ItemStack stack, @Nullable LivingEntity entity) {
        ItemStack nextTierFood = nextTierIfFood(stack, entity);
        return nextTierFood.isEmpty() ? null : Qualities.applyFoodEffects(nextTierFood, nextTierFood.getFoodProperties(entity));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return nextTierIfFood(stack, null).getUseAnimation();
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return nextTierIfFood(stack, entity).getUseDuration(entity);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack qualityStack = player.getItemInHand(hand);
        ItemStack nextTierFood = nextTierIfFood(qualityStack, player);
        if (nextTierFood.isEmpty() || player.getCooldowns().isOnCooldown(nextTierFood.getItem())) return InteractionResultHolder.pass(qualityStack);
        if (nextTierFood.getUseAnimation() == UseAnim.DRINK) return ItemUtils.startUsingInstantly(level, player, hand);
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack qualityStack, Level level, LivingEntity eater) {
        ItemStack oneItemOfNextTier = nextTierIfFood(qualityStack, eater).copyWithCount(1);
        if (oneItemOfNextTier.isEmpty()) return qualityStack;
        ItemStack leftover = oneItemOfNextTier.finishUsingItem(level, eater);
        boolean itemWasUsedUp = oneItemOfNextTier.isEmpty() || leftover != oneItemOfNextTier && !eater.hasInfiniteMaterials();
        if (!itemWasUsedUp) return qualityStack;
        QualityStacks.extractNext(qualityStack, 1);
        if (qualityStack.isEmpty()) return leftover;
        giveOrDropLeftover(level, eater, leftover);
        return QualityStacks.collapseToSingleStack(qualityStack, Integer.MAX_VALUE).orElse(qualityStack);
    }

    private static ItemStack nextTierIfFood(ItemStack qualityStack, @Nullable LivingEntity eater) {
        ItemStack nextTierStack = QualityStacks.peekNext(qualityStack);
        return nextTierStack.getFoodProperties(eater) == null ? ItemStack.EMPTY : nextTierStack;
    }

    private static void giveOrDropLeftover(Level level, LivingEntity eater, ItemStack leftover) {
        if (level.isClientSide || leftover.isEmpty()) return;
        if (!(eater instanceof Player player)) eater.spawnAtLocation(leftover);
        else if (!player.getInventory().add(leftover)) player.drop(leftover, false);
    }
}
