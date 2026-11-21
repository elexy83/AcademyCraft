package cn.academy.client.render.entity;

import cn.lambdalib2.render.mc.LegacyEntityRender;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A renderer that delegates to a list of renderers.
 */
public class RendererList<T extends Entity> extends LegacyEntityRender<T> {

    List<LegacyEntityRender> renderers = new ArrayList<>();

    public RendererList(EntityRendererFactory.Context rm, LegacyEntityRender... rs) {
        super(rm);
        renderers.addAll(Arrays.asList(rs));
    }

    public RendererList append(LegacyEntityRender e) {
        renderers.add(e);
        return this;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void doRender(T ent, double x, double y, double z, float a, float b) {
        for (LegacyEntityRender r : renderers)
            r.doRender(ent, x, y, z, a, b);
    }

    @Override
    protected Identifier getEntityTexture(T entity) {
        return null;
    }

}
