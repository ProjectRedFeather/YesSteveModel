package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Upstream-shaped metadata prefix exchange: which converted containers the client wants, and how
 * their metadata (container preamble + schema manifest) is fragmented back to it.
 */
public final class MetadataPrefixCodec {
    private MetadataPrefixCodec() {
    }

    /** Builds the request for every container in the snapshot, in a deterministic order. */
    public static ModelSessionProto.MetadataPrefixRequest encodeRequest(
            long transferId, RemotePublicationSnapshot snapshot) {
        var request = ModelSessionProto.MetadataPrefixRequest.newInstance()
                .setDataTransferId(transferId);
        snapshot.entries().stream()
                .map(PublicationEntry::containerId)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .forEach(id -> request.addContainerIds(id.bytes()));
        return request;
    }

    /** Splits one container's metadata into terminal-ordered fragments. */
    public static List<ModelSessionProto.MetadataPrefixFragment> encodeFragments(
            long transferId, Hash256 containerId, byte[] payload, int fragmentSize) {
        if (fragmentSize <= 0) {
            throw new IllegalArgumentException("fragmentSize must be positive");
        }
        var fragments = new ArrayList<ModelSessionProto.MetadataPrefixFragment>();
        if (payload.length == 0) {
            fragments.add(ModelSessionProto.MetadataPrefixFragment.newInstance()
                    .setDataTransferId(transferId)
                    .setContainerId(containerId.bytes())
                    .setSequence(0)
                    .setFinalFragment(true)
                    .setPayload(new byte[0]));
            return fragments;
        }
        var sequence = 0;
        for (var offset = 0; offset < payload.length; offset += fragmentSize) {
            var length = Math.min(fragmentSize, payload.length - offset);
            var part = Arrays.copyOfRange(payload, offset, offset + length);
            var last = offset + length >= payload.length;
            fragments.add(ModelSessionProto.MetadataPrefixFragment.newInstance()
                    .setDataTransferId(transferId)
                    .setContainerId(containerId.bytes())
                    .setSequence(sequence++)
                    .setFinalFragment(last)
                    .setPayload(part));
        }
        return fragments;
    }

    /** Reassembles a container's metadata, validating order, continuity and the terminal flag. */
    public static byte[] decodeFragments(List<ModelSessionProto.MetadataPrefixFragment> fragments,
                                         Hash256 expectedContainer) throws IOException {
        if (fragments.isEmpty()) {
            throw new IOException("No metadata prefix fragments");
        }
        var ordered = fragments.stream()
                .sorted(Comparator.comparingInt(ModelSessionProto.MetadataPrefixFragment::getSequence))
                .toList();
        var expectedSequence = 0;
        var size = 0;
        for (var fragment : ordered) {
            if (!new Hash256(fragment.getContainerId().array(), 0, fragment.getContainerId().length())
                    .equals(expectedContainer)) {
                throw new IOException("Metadata prefix is for a different container");
            }
            if (fragment.getSequence() != expectedSequence++) {
                throw new IOException("Metadata prefix sequence is not contiguous");
            }
            if (fragment.getSequence() != ordered.size() - 1 && fragment.getFinalFragment()) {
                throw new IOException("Metadata prefix ends before the last fragment");
            }
            size = Math.addExact(size, fragment.getPayload().length());
        }
        var last = ordered.get(ordered.size() - 1);
        if (!last.getFinalFragment()) {
            throw new IOException("Metadata prefix has no terminal fragment");
        }
        var result = new byte[size];
        var offset = 0;
        for (var fragment : ordered) {
            var part = Arrays.copyOf(fragment.getPayload().array(), fragment.getPayload().length());
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }
}
