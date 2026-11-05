package fourfootnothing.structuresexpanded.client.render;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.ElytraEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.LoadedEntityModels;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.IllagerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;

// Vanilla's elytra layer for illagers (only bipeds get one): Illagossa's flown-in vindicators wear elytras on the way in.
public class IllagerElytraFeature<S extends IllagerEntityRenderState, M extends EntityModel<S>> extends FeatureRenderer<S, M> {

    private final ElytraEntityModel model;
    private final EquipmentRenderer equipment;

    public IllagerElytraFeature(FeatureRendererContext<S, M> context, LoadedEntityModels models, EquipmentRenderer equipment) {
        super(context);
        this.model = new ElytraEntityModel(models.getModelPart(EntityModelLayers.ELYTRA));
        this.equipment = equipment;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, S state, float limbAngle, float limbDistance) {
        BipedEntityRenderState wings = ((GlidingIllagerState) state).structuresexpanded$getWings();
        EquippableComponent equippable = wings == null ? null : wings.equippedChestStack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) {
            return;
        }
        matrices.push();
        matrices.translate(0.0F, 0.0F, 0.125F); // as for players
        model.setAngles(wings);
        equipment.render(EquipmentModel.LayerType.WINGS, equippable.assetId().get(), model, wings.equippedChestStack, matrices, vertexConsumers, light, null);
        matrices.pop();
    }
}
