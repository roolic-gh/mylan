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
package local.mylan.transport.smb.handler.codec;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import local.mylan.transport.smb.protocol.Flags;
import local.mylan.transport.smb.protocol.fscc.FileAlignment;
import local.mylan.transport.smb.protocol.fscc.FileAllInformation;
import local.mylan.transport.smb.protocol.fscc.FileDirectoryInformation;
import local.mylan.transport.smb.protocol.fscc.FileInformation;
import local.mylan.transport.smb.protocol.fscc.FileInformationClass;
import local.mylan.transport.smb.protocol.fscc.FileStandardInformation;
import local.mylan.transport.smb.protocol.fscc.HasFileStandardInformation;

public final class FsccCodecUtils {

    private FsccCodecUtils() {
        // utility class
    }

    static void encodeFileInformation(final ByteBuf byteBuf, final List<? extends FileInformation> fiList) {
        final var lastIndex = fiList.size() - 1;
        int idx = 0;
        for (var fi : fiList) {
            encodeFileInformation(byteBuf, fi, idx++ == lastIndex);
        }
    }

    public static void encodeFileInformation(final ByteBuf byteBuf, final FileInformation fi) {
        encodeFileInformation(byteBuf, fi, true);
    }

    public static void encodeFileInformation(final ByteBuf byteBuf, final FileInformation fi, boolean isLast) {
        switch (fi) {
            case FileAllInformation fai -> encodeFileAllInformation(byteBuf, fai);
            case FileStandardInformation fsi -> encodeFileStandardInformation(byteBuf, fsi);
            case FileDirectoryInformation fdi -> encodeFileDirectoryInformation(byteBuf, fdi, isLast);
            default -> throw new IllegalStateException("Unsupported FileInformation class " + fi);
        }
    }

    public static List<FileInformation> decodeFileInformationAsList(final ByteBuf byteBuf,
        final FileInformationClass fic) {

        final var result = new ArrayList<FileInformation>();
        while (byteBuf.readableBytes() > 8) {
            result.add(decodeFileInformation(byteBuf, fic));
        }
        return result;
    }

    public static FileInformation decodeFileInformation(final ByteBuf byteBuf, final FileInformationClass fic) {
        return switch (fic) {
            case FileAllInformation -> decodeFileAllInformation(byteBuf);
            case FileStandardInformation -> decodeFileStandardInformation(byteBuf);
            case FileDirectoryInformation -> decodeFileDirectoryInformation(byteBuf);
            default -> throw new IllegalStateException("Unsupported FileInformation class " + fic);
        };
    }

    // MS-FSCC #2.4.2 FileAllInformation

    private static void encodeFileAllInformation(final ByteBuf byteBuf, final FileAllInformation fi) {
        final var pos = byteBuf.writerIndex();

        byteBuf.writeLongLE(fi.creationTime());
        byteBuf.writeLongLE(fi.lastAccessTime());
        byteBuf.writeLongLE(fi.lastWriteTime());
        byteBuf.writeLongLE(fi.changeTime());
        byteBuf.writeIntLE(fi.fileAttributes().asIntValue());
        byteBuf.writeZero(4); // reserved

        encodeFileStandardInformation(byteBuf, fi);

        byteBuf.writeLongLE(fi.indexNumber());
        byteBuf.writeIntLE(fi.eaSize());
        byteBuf.writeIntLE(fi.accessFlags().asIntValue());
        byteBuf.writeLongLE(fi.currentByteOffset());
        byteBuf.writeIntLE(fi.fileModeFlags().asIntValue());
        byteBuf.writeIntLE(fi.fileAlignment().code());

        if (fi.fileName() != null) {
            byteBuf.writeIntLE(fi.fileName().length() * 2);
            byteBuf.writeCharSequence(fi.fileName(), StandardCharsets.UTF_16LE);
        } else {
            byteBuf.writeIntLE(0);
        }
        CodecUtils.alignWriter(byteBuf, pos, 8);
    }

    private static FileAllInformation decodeFileAllInformation(final ByteBuf byteBuf) {
        final var fi = new FileAllInformation();

        fi.setCreationTime(byteBuf.readLongLE());
        fi.setLastAccessTime(byteBuf.readLongLE());
        fi.setLastWriteTime(byteBuf.readLongLE());
        fi.setChangeTime(byteBuf.readLongLE());
        fi.setFileAttributes(new Flags<>(byteBuf.readIntLE()));
        byteBuf.skipBytes(4); // reserved

        readFileStandardInformation(byteBuf, fi);

        fi.setIndexNumber(byteBuf.readLongLE());
        fi.setEaSize(byteBuf.readIntLE());
        fi.setAccessFlags(new Flags<>(byteBuf.readIntLE()));
        fi.setCurrentByteOffset(byteBuf.readLongLE());
        fi.setFileModeFlags(new Flags<>(byteBuf.readIntLE()));
        fi.setFileAlignment(FileAlignment.fromCode(byteBuf.readIntLE()));
        final var nameLength = byteBuf.readIntLE();
        fi.setFileName(
            nameLength > 0 ? byteBuf.readCharSequence(nameLength, StandardCharsets.UTF_16LE).toString() : "");
        return fi;
    }

    // MS-FSCC #2.4.47 FileStandardInformation

    private static void encodeFileStandardInformation(final ByteBuf byteBuf, final HasFileStandardInformation fi){
        byteBuf.writeLongLE(fi.allocationSize());
        byteBuf.writeLongLE(fi.endOfFile());
        byteBuf.writeIntLE(fi.numberOfLinks());
        byteBuf.writeByte(fi.isDeletePending() ? 1 : 0);
        byteBuf.writeByte(fi.isDirectory() ? 1 : 0);
        byteBuf.writeZero(2); // reserved
    }

    private static FileInformation decodeFileStandardInformation(final ByteBuf byteBuf){
        final var fi = new FileStandardInformation();
        readFileStandardInformation(byteBuf, fi);
        return fi;
    }

    private static void readFileStandardInformation(final ByteBuf byteBuf, final HasFileStandardInformation fi){
        fi.setAllocationSize(byteBuf.readLongLE());
        fi.setEndOfFile(byteBuf.readLongLE());
        fi.setNumberOfLinks(byteBuf.readIntLE());
        fi.setDeletePending(byteBuf.readUnsignedByte() != 0);
        fi.setDirectory(byteBuf.readUnsignedByte() != 0);
        byteBuf.skipBytes(2); // reserved
    }

    // MS-FSCC #2.4.10 FileDirectoryInformation

    private static void encodeFileDirectoryInformation(final ByteBuf byteBuf, final FileDirectoryInformation fi,
        boolean isLast) {

        final var pos = byteBuf.writerIndex();
        byteBuf.writeZero(4); // next entry offset
        byteBuf.writeIntLE(fi.fileIndex());
        byteBuf.writeLongLE(fi.creationTime());
        byteBuf.writeLongLE(fi.lastAccessTime());
        byteBuf.writeLongLE(fi.lastWriteTime());
        byteBuf.writeLongLE(fi.changeTime());
        byteBuf.writeLongLE(fi.endOfFile());
        byteBuf.writeLongLE(fi.allocationSize());
        byteBuf.writeIntLE(fi.fileAttributes().asIntValue());
        byteBuf.writeIntLE(fi.fileName().length() * 2);
        byteBuf.writeCharSequence(fi.fileName(), StandardCharsets.UTF_16LE);
        CodecUtils.alignWriter(byteBuf, pos, 8);
        if (!isLast) {
            byteBuf.setIntLE(pos, byteBuf.writerIndex() - pos);
        }
    }

    private static FileDirectoryInformation decodeFileDirectoryInformation(final ByteBuf byteBuf) {
        final var fi = new FileDirectoryInformation();
        final var pos = byteBuf.readerIndex();
        final var nextEntryOffset = byteBuf.readIntLE();
        fi.setFileIndex(byteBuf.readIntLE());
        fi.setCreationTime(byteBuf.readLongLE());
        fi.setLastAccessTime(byteBuf.readLongLE());
        fi.setLastWriteTime(byteBuf.readLongLE());
        fi.setChangeTime(byteBuf.readLongLE());
        fi.setEndOfFile(byteBuf.readLongLE());
        fi.setAllocationSize(byteBuf.readLongLE());
        fi.setFileAttributes(new Flags<>(byteBuf.readIntLE()));
        final var nameLength = byteBuf.readIntLE();
        fi.setFileName(byteBuf.readCharSequence(nameLength, StandardCharsets.UTF_16LE).toString());
        if (nextEntryOffset > 0) {
            byteBuf.readerIndex(pos + nextEntryOffset);
        }
        return fi;
    }
}
