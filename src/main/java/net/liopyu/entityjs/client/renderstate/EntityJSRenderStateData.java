package net.liopyu.entityjs.client.renderstate;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import net.minecraft.world.entity.Entity;

public final class EntityJSRenderStateData {
    public static final DataTicket<Entity> ENTITY = DataTickets.create("entityjs_entity", Entity.class);

    private EntityJSRenderStateData() {
    }
}
