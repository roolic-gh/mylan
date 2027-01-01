/*
 * Copyright 2026 Ruslan Kashapov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package local.mylan.transport.smb.protocol.flows;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import javax.annotation.Nonnull;
import local.mylan.transport.smb.api.DataFragment;
import local.mylan.transport.smb.exceptions.SmbException;
import local.mylan.transport.smb.protocol.Flags;
import local.mylan.transport.smb.protocol.Smb2Dialect;
import local.mylan.transport.smb.protocol.Smb2Request;
import local.mylan.transport.smb.protocol.Smb2Response;
import local.mylan.transport.smb.protocol.SmbError;
import local.mylan.transport.smb.protocol.details.ConnectionDetails;
import local.mylan.transport.smb.protocol.smb2.Smb2Channel;
import local.mylan.transport.smb.protocol.smb2.Smb2ErrorResponse;
import local.mylan.transport.smb.protocol.smb2.Smb2ReadFlags;
import local.mylan.transport.smb.protocol.smb2.Smb2ReadRequest;
import local.mylan.transport.smb.protocol.smb2.Smb2ReadResponse;

public class ClientReadFlow extends AbstractClientFlow<DataFragment> {

    private final UUID fileId;
    private final ByteBuf buf;
    private final int maxSize;
    private final int length;
    private final Smb2Dialect dialect;

    private int toRead;
    private long curOffset;

    public ClientReadFlow(final RequestSender sender, final ConnectionDetails connDetails,
        final UUID fileId, final long offset, final int length) {

        super(sender);
        this.fileId = fileId;
        this.length = length;
        curOffset = offset;
        toRead = length;
        maxSize = connDetails.maxReadSize();
        dialect = connDetails.dialect();
        buf = Unpooled.wrappedBuffer(new byte[length]);
        buf.readerIndex(0);
        buf.writerIndex(0);
    }

    @Override
    protected Smb2Request initialRequest() {
        return readRequest();
    }

    @Override
    public void handleResponse(@Nonnull final Smb2Response response) {
        try {
            final var status = response.header().status();
            if (response instanceof Smb2ReadResponse read && status == SmbError.STATUS_SUCCESS) {
                final var data = read.data();
                buf.writeBytes(data);
                curOffset += data.length;
                toRead -= data.length;
                if (toRead > 0) {
                    // request remaining data
                    sendRequest(readRequest());
                } else {
                    completeFuture.set(new DataFragment(ByteBufUtil.getBytes(buf), false));
                }
            } else if (response instanceof Smb2ErrorResponse && status == SmbError.STATUS_END_OF_FILE) {
                completeFuture.set(new DataFragment(ByteBufUtil.getBytes(buf), true));
            } else {
                throw new SmbException("Unexpected Read response" + response);
            }

        } catch (Exception e) {
            completeFuture.setException(e);
        }
    }

    private Smb2Request readRequest() {
        final var request = new Smb2ReadRequest();
        request.setFlags(new Flags<>());
        request.setOffset(curOffset);
        final var len = Math.min(maxSize, toRead);
        request.setLength(len);
        request.setFileId(fileId);
        request.setChannel(Smb2Channel.SMB2_CHANNEL_NONE);
        // MS-SMB2 #3.2.4.6 Application Requests Reading from a File or Named Pipe
        request.setPadding(0x50); // default
        request.setMinCount(0); // default
        if (dialect.equalsOrHigher(Smb2Dialect.SMB3_0_2)) {
            request.flags().set(Smb2ReadFlags.SMB2_READFLAG_READ_UNBUFFERED, true);
        }
        if (dialect != Smb2Dialect.SMB2_0_2) {
            request.header().setCreditCharge(1 + (len - 1) / 65536);
        }
        return request;
    }
}
