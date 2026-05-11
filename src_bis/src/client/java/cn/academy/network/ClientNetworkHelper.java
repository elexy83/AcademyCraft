package cn.academy.network;

import cn.academy.ability.Skill;
import cn.academy.ability.context.ContextManager;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.ACDataAttachments;
import cn.academy.datapart.CPData;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

@Environment(EnvType.CLIENT)
public class ClientNetworkHelper implements IClientSender {

    public static void registerClientReceivers() {
        NetworkManager.clientSender = new ClientNetworkHelper();

        ClientPlayNetworking.registerGlobalReceiver(
                NetworkManager.ID_CTX_ACTIVATED, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextActivatedOnClient(
                                payload.serverID(), payload.typeId(), null, null)));

        ClientPlayNetworking.registerGlobalReceiver(
                NetworkManager.ID_CTX_MESSAGE, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextMessageOnClient(
                                payload.serverID(), payload.channel(),
                                new Object[]{payload.argsJson()})));

        ClientPlayNetworking.registerGlobalReceiver(
                NetworkManager.ID_CTX_TERMINATE, (payload, context) ->
                    context.client().execute(() ->
                        ContextManager.instance.onContextTerminateOnClient(payload.serverID())));

        ClientPlayNetworking.registerGlobalReceiver(
                NetworkManager.ID_CP_SYNC, (payload, context) ->
                    context.client().execute(() -> {
                        if (context.client().player != null) {
                            CPData cpData = CPData.get(context.client().player);
                            cpData.setCP(payload.cp());
                            cpData.setOverload(payload.overload());
                            cpData.setActivateState(context.client().player, payload.activated());
                        }
                    }));

        ClientPlayNetworking.registerGlobalReceiver(
                NetworkManager.ID_ABILITY_SYNC, (payload, context) ->
                    context.client().execute(() -> {
                        if (context.client().player != null && !payload.nbt().isEmpty()) {
                            context.client().player.setAttached(
                                ACDataAttachments.ABILITY_DATA, AbilityData.fromNbt(payload.nbt()));
                        }
                    }));
    }

    @Override
    public void sendContextActivate(String typeId, Skill skill) {
        ClientPlayNetworking.send(
                new NetworkManager.ContextActivatePayload(typeId, skill.getFullName()));
    }

    @Override
    public void sendContextMessage(int serverID, String channel, Object[] args) {
        String argsJson = args.length > 0 ? args[0].toString() : "";
        NetworkManager.ContextMessagePayload pkt = new NetworkManager.ContextMessagePayload(serverID, channel, argsJson);
        ClientPlayNetworking.send(pkt);
    }
}
