package cn.academy.enemy.esper.client;

import cn.academy.enemy.client.HairLocks;
import cn.academy.enemy.client.HairLocks.Lock;
import cn.academy.enemy.client.HairLocks.Seg;
import cn.academy.enemy.esper.EntityRogueEsper;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

/**
 * The model of a girl among the rogue espers (client only): the player model with the slim arms, and what sticks out of
 * her head, which depends on her skin: the locks of her hair (they hang, fly back when she runs, swing with her steps), a
 * visor, headphones (HairLocks). LOCKS is the same as in tools/esper/esper_girls.py, which paints the skins and draws their
 * previews: change both.
 */
public final class EsperGirlModel extends RogueEsperRender.Model {

    /** For each girl, from the skin EntityRogueEsper.GIRLS on. */
    private static final Lock[][] LOCKS = {
            { sheet(-2.9f, 4.2f), sheet(0, 4.3f), sheet(2.9f, 4.2f) },   // the long straight hair down her back
            { new Lock(4.6f, -6.2f, 0.8f, 1, new Seg(3, 5, 3, 24, 0, 0.25f, 0.1f, -0.62f),   // the ponytail high on her left
                    new Seg(2, 6, 2, 56, 16, 0.45f, -0.1f, 0.42f)) },
            { cup(-5), cup(5) },   // the headphones
            {},   // the platinum hair: too short
            { new Lock(0, -5.6f, 4.6f, 1, new Seg(3, 5, 3, 24, 0, 0.1f, 0.55f, 0),   // the ponytail, the visor of her cap
                    new Seg(2, 6, 2, 56, 16, 0.4f, -0.35f, 0)),
              new Lock(0, -5.9f, -5.9f, 0, 2.8f, 0.55f, 3.2f, new Seg(3, 1, 1, 56, 26, 0, 0, 0)) },
            { twin(-1), twin(1) },   // the twin tails
    };

    private static Lock sheet(float x, float z) {
        return new Lock(x, -3, z, 0.5f, new Seg(3, 6, 1, 56, 16, 0, 0.05f, 0), new Seg(3, 6, 1, 56, 23, 0, 0.03f, 0));
    }

    private static Lock cup(float x) {
        return new Lock(x, -5.4f, 0, 0, new Seg(1, 3, 3, 56, 16, 0.6f, 0, 0));
    }

    private static Lock twin(int side) {
        return new Lock(4.6f * side, -6.4f, 1.4f, 1, new Seg(3, 5, 3, 24, 0, 0, 0.08f, -0.5f * side),
                new Seg(2, 6, 2, 56, 16, 0.35f, -0.05f, 0.36f * side));
    }

    private final HairLocks locks;

    /** @param girl her number among the girls: her skin - EntityRogueEsper.GIRLS */
    public EsperGirlModel(int girl) {
        super(root(LOCKS[girl]), true);
        locks = new HairLocks(head, LOCKS[girl]);
    }

    private static ModelPart root(Lock[] locks) {
        ModelData data = PlayerEntityModel.getTexturedModelData(Dilation.NONE, true);
        HairLocks.addTo(data.getRoot().getChild("head"), locks);
        return TexturedModelData.of(data, 64, 64).createModel();
    }

    @Override
    public void setAngles(EntityRogueEsper e, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {
        super.setAngles(e, limbAngle, limbDistance, age, headYaw, headPitch);
        locks.swing(limbAngle * 0.6662f, limbDistance, age);
    }

}
