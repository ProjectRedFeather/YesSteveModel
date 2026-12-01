package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.proto.network.model.ModelSessionProto;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Upstream-shaped presentation exchange: previews, icons and pack covers are requested by slot and
 * delivered as offset-carrying fragments (payload rides outside the proto). Previews are encoded
 * here; icons and pack covers share the identical fragment layout.
 */
public final class PresentationPageCodec {
    private PresentationPageCodec() {
    }

    public static ModelSessionProto.PresentationPageRequest encodeRequest(
            long transferId,
            List<ModelSessionProto.PreviewMember> previews,
            List<ModelSessionProto.IconMember> icons,
            List<ModelSessionProto.PackCoverMember> covers) {
        var request = ModelSessionProto.PresentationPageRequest.newInstance()
                .setDataTransferId(transferId);
        previews.forEach(request::addPreviews);
        icons.forEach(request::addIcons);
        covers.forEach(request::addPackCovers);
        return request;
    }

    public static ModelSessionProto.PreviewMember previewMember(int slot, byte[] modelHash,
                                                                byte[] containerId) {
        return ModelSessionProto.PreviewMember.newInstance()
                .setSlot(slot)
                .setModelId(modelHash)
                .setContainerId(containerId);
    }

    /** A preview fragment plus the bytes it covers, mirroring upstream's header+raw layout. */
    public record PreviewPiece(ModelSessionProto.PreviewFragment fragment, byte[] data) {
        public PreviewPiece {
            data = data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }
    }

    public static List<PreviewPiece> encodePreviewFragments(
            long transferId, int slot, byte[] data, int fragmentSize) {
        if (fragmentSize <= 0) {
            throw new IllegalArgumentException("fragmentSize must be positive");
        }
        var pieces = new java.util.ArrayList<PreviewPiece>();
        for (var offset = 0; offset <= data.length; offset += fragmentSize) {
            var length = Math.min(fragmentSize, data.length - offset);
            var last = offset + length >= data.length;
            var fragment = ModelSessionProto.PreviewFragment.newInstance()
                    .setDataTransferId(transferId)
                    .setSlot(slot)
                    .setOffset(offset)
                    .setFinalFragment(last)
                    .setDelivery(ModelSessionProto.PresentationDelivery.PRESENTATION_DELIVERY_DATA);
            pieces.add(new PreviewPiece(fragment, Arrays.copyOfRange(data, offset, offset + length)));
            if (last) {
                break;
            }
        }
        return pieces;
    }

    /** Marks a preview as unavailable, as upstream does for models without a thumbnail. */
    public static ModelSessionProto.PreviewFragment unavailable(long transferId, int slot) {
        return ModelSessionProto.PreviewFragment.newInstance()
                .setDataTransferId(transferId)
                .setSlot(slot)
                .setOffset(0)
                .setFinalFragment(true)
                .setDelivery(ModelSessionProto.PresentationDelivery.PRESENTATION_DELIVERY_UNAVAILABLE);
    }

    /** Reassembles a preview; empty when the server marked it unavailable. */
    public static Optional<byte[]> decodePreviewFragments(
            List<PreviewPiece> pieces, int expectedSlot) throws IOException {
        if (pieces.isEmpty()) {
            throw new IOException("No preview fragments");
        }
        var ordered = pieces.stream()
                .sorted((left, right) -> Long.compare(left.fragment().getOffset(), right.fragment().getOffset()))
                .toList();
        var delivery = ordered.get(0).fragment().getDelivery();
        if (delivery == ModelSessionProto.PresentationDelivery.PRESENTATION_DELIVERY_UNAVAILABLE) {
            return Optional.empty();
        }
        long nextOffset = 0;
        for (var piece : ordered) {
            var fragment = piece.fragment();
            if (fragment.getSlot() != expectedSlot) {
                throw new IOException("Preview fragment is for a different slot");
            }
            if (fragment.getOffset() != nextOffset) {
                throw new IOException("Preview fragments are not contiguous");
            }
            nextOffset += piece.data().length;
        }
        var last = ordered.get(ordered.size() - 1);
        if (!last.fragment().getFinalFragment()) {
            throw new IOException("Preview stream has no terminal fragment");
        }
        var result = new byte[(int) nextOffset];
        for (var piece : ordered) {
            System.arraycopy(piece.data(), 0, result, (int) piece.fragment().getOffset(), piece.data().length);
        }
        return Optional.of(result);
    }
}
