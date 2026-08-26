package net.liopyu.entityjs.client.living.model;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.liopyu.entityjs.builders.living.BaseLivingEntityBuilder;
import net.liopyu.entityjs.client.living.KubeJSEntityRenderer;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EntityJSBlockAndItemGeoLayer<T extends LivingEntity & IAnimatableJS> extends BlockAndItemGeoLayer<T, Void, EntityJSLivingEntityRenderState> {
    public static final DataTicket<Map> ITEM_STACKS_BY_BONE = DataTickets.create("entityjs_item_stacks_by_bone", Map.class);

    private final BaseLivingEntityBuilder<T> builder;
    private final String entityName;

    public EntityJSBlockAndItemGeoLayer(EntityRendererProvider.Context context, KubeJSEntityRenderer<T> renderer, BaseLivingEntityBuilder<T> builder) {
        super(context, renderer);
        this.builder = builder;
        this.entityName = renderer.entityName();
    }

    @Override
    protected List<RenderData> getRelevantBones(T animatable, Void relatedObject, EntityJSLivingEntityRenderState renderState, float partialTick) {
        return renderState.getOrDefaultGeckolibData(CONTENTS, List.of());
    }

    @Override
    public void addRenderData(T animatable, Void relatedObject, EntityJSLivingEntityRenderState renderState, float partialTick) {
        if (builder.addRenderItemLayer == null) {
            renderState.addGeckolibData(CONTENTS, List.of());
            renderState.addGeckolibData(ITEM_STACKS_BY_BONE, Map.of());
            return;
        }

        String boneName;

        try {
            boneName = builder.addRenderItemLayer.apply(animatable);
        } catch (Throwable throwable) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName + " builder for field: addRenderItemLayer.", throwable);
            renderState.addGeckolibData(CONTENTS, List.of());
            renderState.addGeckolibData(ITEM_STACKS_BY_BONE, Map.of());
            return;
        }

        ItemStack stack = animatable.getMainHandItem();

        if (boneName == null || boneName.isBlank() || stack.isEmpty()) {
            renderState.addGeckolibData(CONTENTS, List.of());
            renderState.addGeckolibData(ITEM_STACKS_BY_BONE, Map.of());
            return;
        }

        ItemDisplayContext displayContext = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ItemStackRenderState itemRenderState = new ItemStackRenderState();
        this.itemModelResolver.updateForLiving(itemRenderState, stack, displayContext, animatable);
        renderState.addGeckolibData(CONTENTS, List.of(RenderData.item(boneName, displayContext, itemRenderState)));

        Map<String, ItemStack> stacksByBone = new HashMap<>();
        stacksByBone.put(boneName, stack);
        renderState.addGeckolibData(ITEM_STACKS_BY_BONE, stacksByBone);
    }

    @Override
    protected void submitItemStackRender(PoseStack poseStack, GeoBone bone, ItemStackRenderState itemStackRenderState, ItemDisplayContext displayContext, EntityJSLivingEntityRenderState renderState, SubmitNodeCollector submitNodeCollector, int packedLight) {
        T entity = (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
        ItemStack stack = getStackForBone(renderState, bone.name());

        if (entity != null && builder.itemModelJSBuilder != null && builder.itemModelJSBuilder.renderItem != null) {
            var context = new ContextUtils.ItemBoneRenderContext<>(this, poseStack, bone, stack, entity, renderState, submitNodeCollector, renderState.getPartialTick(), packedLight, OverlayTexture.NO_OVERLAY);
            EntityJSHelperClass.consumerCallback(builder.itemModelJSBuilder.renderItem, context, "[EntityJS]: Error in " + entityName + " item model builder for field: renderItem.");
        }

        super.submitItemStackRender(poseStack, bone, itemStackRenderState, displayContext, renderState, submitNodeCollector, packedLight);
    }

    private ItemStack getStackForBone(EntityJSLivingEntityRenderState renderState, String boneName) {
        Map stacksByBone = renderState.getOrDefaultGeckolibData(ITEM_STACKS_BY_BONE, Map.of());
        Object stack = stacksByBone.get(boneName);

        return stack instanceof ItemStack itemStack ? itemStack : ItemStack.EMPTY;
    }
}
