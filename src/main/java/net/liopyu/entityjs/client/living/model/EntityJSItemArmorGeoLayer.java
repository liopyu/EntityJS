package net.liopyu.entityjs.client.living.model;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.ItemArmorGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.liopyu.entityjs.client.living.KubeJSEntityRenderer;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EntityJSItemArmorGeoLayer<T extends LivingEntity & IAnimatableJS> extends ItemArmorGeoLayer<T, Void, EntityJSLivingEntityRenderState> {
    private final ItemArmorJSBuilder<T> armorBuilder;
    private final String entityName;

    public EntityJSItemArmorGeoLayer(KubeJSEntityRenderer<T> renderer, EntityRendererProvider.Context context, ItemArmorJSBuilder<T> armorBuilder, String entityName) {
        super(renderer, context);
        this.armorBuilder = armorBuilder;
        this.entityName = entityName;
    }

    @Override
    protected List<RenderData> getRelevantBones(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass) {
        T entity = getEntity(renderPass.renderState());

        if (entity == null || !shouldRenderLayer(entity)) {
            return List.of();
        }

        List<RenderData> renderData = new ArrayList<>();

        for (ItemArmorJSBuilder.ArmorBoneMapping<T> mapping : armorBuilder.armorBoneMappings) {
            String boneName = resolveBoneName(mapping.boneName(), entity);

            if (boneName != null && !boneName.isBlank()) {
                renderData.add(renderDataForPart(boneName, mapping.part()));
            }
        }

        for (var entry : armorBuilder.armorBoneToSlotMap.entrySet()) {
            String boneName = entry.getKey();

            if (boneName != null && !boneName.isBlank()) {
                renderData.add(renderDataForSlot(boneName, entry.getValue()));
            }
        }

        return renderData;
    }

    @Override
    protected ItemStack getEquipmentStack(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, GeoBone bone, RenderData data) {
        T entity = getEntity(renderPass.renderState());
        EquipmentSlot slot = findMappedSlot(entity, bone.name());

        if (entity != null && slot != null) {
            return entity.getItemBySlot(slot);
        }

        return super.getEquipmentStack(renderPass, bone, data);
    }

    @Override
    protected void submitRenderForBone(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector, RenderData data, GeoBone bone) {
        T entity = getEntity(renderPass.renderState());

        if (entity != null && armorBuilder.renderBone != null) {
            var context = new ContextUtils.RenderBoneContext<>(this, renderPass.poseStack(), entity, bone, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(armorBuilder.renderBone, context, "[EntityJS]: Error in " + entityName + " armor builder for field: renderBone.");
        }

        super.submitRenderForBone(renderPass, submitNodeCollector, data, bone);
    }

    @Override
    protected void renderVanillaEquippable(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector, RenderData data, GeoBone bone, ItemStack armorStack, PoseStack poseStack, Model<?> model, ModelPart modelPart, ResourceKey<EquipmentAsset> equipmentAsset) {
        T entity = getEntity(renderPass.renderState());

        if (entity != null && armorBuilder.vanillaArmorRenderConsumer != null) {
            var context = new ContextUtils.VanillaArmorRenderContext<>(this, poseStack, entity, bone, data.armorSegment().equipmentSlot, armorStack, modelPart, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(armorBuilder.vanillaArmorRenderConsumer, context, "[EntityJS]: Error in " + entityName + " armor builder for field: renderArmor.");
        }

        super.renderVanillaEquippable(renderPass, submitNodeCollector, data, bone, armorStack, poseStack, model, modelPart, equipmentAsset);
    }

    private T getEntity(EntityJSLivingEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    private boolean shouldRenderLayer(T entity) {
        if (armorBuilder.addArmorItemLayer == null) {
            return true;
        }

        try {
            return Boolean.TRUE.equals(armorBuilder.addArmorItemLayer.test(entity));
        } catch (Throwable throwable) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName + " armor builder for field: withArmorItemLayer.", throwable);
            return false;
        }
    }

    private String resolveBoneName(java.util.function.Function<T, String> boneName, T entity) {
        try {
            return boneName.apply(entity);
        } catch (Throwable throwable) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName + " armor builder while resolving armor bone name.", throwable);
            return null;
        }
    }

    private EquipmentSlot findMappedSlot(T entity, String boneName) {
        for (ItemArmorJSBuilder.ArmorBoneMapping<T> mapping : armorBuilder.armorBoneMappings) {
            if (entity == null) {
                continue;
            }

            String mappedBoneName = resolveBoneName(mapping.boneName(), entity);

            if (boneName.equals(mappedBoneName)) {
                return mapping.slot();
            }
        }

        return armorBuilder.armorBoneToSlotMap.get(boneName);
    }

    private RenderData renderDataForSlot(String boneName, EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD) {
            return RenderData.head(boneName);
        } else if (slot == EquipmentSlot.CHEST) {
            return inferChestRenderData(boneName);
        } else if (slot == EquipmentSlot.LEGS) {
            return inferLegRenderData(boneName);
        } else if (slot == EquipmentSlot.FEET) {
            return inferFootRenderData(boneName);
        } else if (slot == EquipmentSlot.OFFHAND) {
            return RenderData.leftArm(boneName);
        }

        return RenderData.rightArm(boneName);
    }

    private RenderData renderDataForPart(String boneName, ItemArmorJSBuilder.ArmorPart part) {
        return switch (part) {
            case HEAD -> RenderData.head(boneName);
            case BODY -> RenderData.body(boneName);
            case LEFT_ARM -> RenderData.leftArm(boneName);
            case RIGHT_ARM -> RenderData.rightArm(boneName);
            case LEFT_LEG -> RenderData.leftLeg(boneName);
            case RIGHT_LEG -> RenderData.rightLeg(boneName);
            case LEFT_FOOT -> RenderData.leftFoot(boneName);
            case RIGHT_FOOT -> RenderData.rightFoot(boneName);
        };
    }

    private RenderData inferChestRenderData(String boneName) {
        String normalized = boneName.toLowerCase(Locale.ROOT);

        if (normalized.contains("left") && (normalized.contains("arm") || normalized.contains("shoulder"))) {
            return RenderData.leftArm(boneName);
        } else if (normalized.contains("right") && (normalized.contains("arm") || normalized.contains("shoulder"))) {
            return RenderData.rightArm(boneName);
        }

        return RenderData.body(boneName);
    }

    private RenderData inferLegRenderData(String boneName) {
        return boneName.toLowerCase(Locale.ROOT).contains("left") ? RenderData.leftLeg(boneName) : RenderData.rightLeg(boneName);
    }

    private RenderData inferFootRenderData(String boneName) {
        return boneName.toLowerCase(Locale.ROOT).contains("left") ? RenderData.leftFoot(boneName) : RenderData.rightFoot(boneName);
    }
}
