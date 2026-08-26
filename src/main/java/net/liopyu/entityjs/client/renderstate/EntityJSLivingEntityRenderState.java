package net.liopyu.entityjs.client.renderstate;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class EntityJSLivingEntityRenderState extends LivingEntityRenderState implements GeoRenderState {
    private final Map<DataTicket<?>, Object> dataMap = new HashMap<>();

    @Override
    public Map<DataTicket<?>, Object> getDataMap() {
        return dataMap;
    }

    @Override
    public <D> void addGeckolibData(DataTicket<D> dataTicket, D data) {
        GeoRenderState.super.addGeckolibData(dataTicket, data);
    }

    @Override
    public boolean hasGeckolibData(DataTicket<?> dataTicket) {
        return GeoRenderState.super.hasGeckolibData(dataTicket);
    }

    @Override
    public <D> D getGeckolibData(DataTicket<D> dataTicket) {
        return GeoRenderState.super.getGeckolibData(dataTicket);
    }

    @Override
    public <D> D getOrDefaultGeckolibData(DataTicket<D> dataTicket, D defaultValue) {
        return GeoRenderState.super.getOrDefaultGeckolibData(dataTicket, defaultValue);
    }

    @Override
    public <D> D getOrDefaultGeckolibData(DataTicket<D> dataTicket, Supplier<D> defaultValue) {
        return GeoRenderState.super.getOrDefaultGeckolibData(dataTicket, defaultValue);
    }
}
