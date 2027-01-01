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
package local.mylan.transport.smb.protocol.fscc;

import local.mylan.transport.smb.protocol.Flags;
import local.mylan.transport.smb.protocol.smb2.Smb2AccessMask;

/**
 * Addresses MS-FSCC (#2.4.2 FileAllInformation)
 */
public class FileAllInformation implements FileInformation, HasFileStandardInformation {
    private long creationTime;
    private long lastAccessTime;
    private long lastWriteTime;
    private long changeTime;
    private Flags<FileAttributeFlags> fileAttributes;
    private long allocationSize;
    private long endOfFile;
    private int numberOfLinks;
    private boolean isDeletePending;
    private boolean isDirectory;
    private long indexNumber;
    private int eaSize;
    private Flags<Smb2AccessMask> accessFlags;
    private long currentByteOffset;
    private Flags<FileModeFlags> fileModeFlags;
    private FileAlignment fileAlignment;
    private String fileName;

    public long creationTime() {
        return creationTime;
    }

    public void setCreationTime(final long creationTime) {
        this.creationTime = creationTime;
    }

    public long lastAccessTime() {
        return lastAccessTime;
    }

    public void setLastAccessTime(final long lastAccessTime) {
        this.lastAccessTime = lastAccessTime;
    }

    public long lastWriteTime() {
        return lastWriteTime;
    }

    public void setLastWriteTime(final long lastWriteTime) {
        this.lastWriteTime = lastWriteTime;
    }

    public long changeTime() {
        return changeTime;
    }

    public void setChangeTime(final long changeTime) {
        this.changeTime = changeTime;
    }

    public Flags<FileAttributeFlags> fileAttributes() {
        return fileAttributes;
    }

    public void setFileAttributes(
        final Flags<FileAttributeFlags> fileAttributes) {
        this.fileAttributes = fileAttributes;
    }

    @Override
    public long allocationSize() {
        return allocationSize;
    }

    @Override
    public void setAllocationSize(final long allocationSize) {
        this.allocationSize = allocationSize;
    }

    @Override
    public long endOfFile() {
        return endOfFile;
    }

    @Override
    public void setEndOfFile(final long endOfFile) {
        this.endOfFile = endOfFile;
    }

    @Override
    public int numberOfLinks() {
        return numberOfLinks;
    }

    @Override
    public void setNumberOfLinks(final int numberOfLinks) {
        this.numberOfLinks = numberOfLinks;
    }

    @Override
    public boolean isDeletePending() {
        return isDeletePending;
    }

    @Override
    public void setDeletePending(final boolean deletePending) {
        isDeletePending = deletePending;
    }

    @Override
    public boolean isDirectory() {
        return isDirectory;
    }

    @Override
    public void setDirectory(final boolean directory) {
        isDirectory = directory;
    }

    public long indexNumber() {
        return indexNumber;
    }

    public void setIndexNumber(final long indexNumber) {
        this.indexNumber = indexNumber;
    }

    public int eaSize() {
        return eaSize;
    }

    public void setEaSize(final int eaSize) {
        this.eaSize = eaSize;
    }

    public Flags<Smb2AccessMask> accessFlags() {
        return accessFlags;
    }

    public void setAccessFlags(
        final Flags<Smb2AccessMask> accessFlags) {
        this.accessFlags = accessFlags;
    }

    public long currentByteOffset() {
        return currentByteOffset;
    }

    public void setCurrentByteOffset(final long currentByteOffset) {
        this.currentByteOffset = currentByteOffset;
    }

    public Flags<FileModeFlags> fileModeFlags() {
        return fileModeFlags;
    }

    public void setFileModeFlags(
        final Flags<FileModeFlags> fileModeFlags) {
        this.fileModeFlags = fileModeFlags;
    }

    public FileAlignment fileAlignment() {
        return fileAlignment;
    }

    public void setFileAlignment(final FileAlignment fileAlignment) {
        this.fileAlignment = fileAlignment;
    }

    public String fileName() {
        return fileName;
    }

    public void setFileName(final String fileName) {
        this.fileName = fileName;
    }
}
