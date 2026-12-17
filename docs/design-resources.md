# Network Resources

< Back to [TOC](index.md)

- [Devices](#devices)
- [Device accounts](#device-accounts)
- [Shared resources](#shared-resources)
- [Bookmarks](#bookmarks)
- [Server local resources](#server-local-resources)
- [Navigation and shortcuts](#navigation-and-shortcuts)

### Devices

In the system `device` means phisical device within local network, which exposes
containing files and folders for external access via the OS defined mechanisms
or dedicated software running.

The device is identified by its unique `name` (`netbios name` for SMB devices
and `hostname` for NFS devices). Device expected to be bound to one or more
IP addresses and single network protocol (SMB or NFS) it uses for remote access
to shared resources.

If DHCP is used witin network then actual device addresses may change in time.
Keeping device list, their online status and their addresses up-to-date is
automated by Discovery Service (TBD). Device information can be also updated
manually (via REST API for now) by administrator.

Network device list is available for every registered users. It makes possible 
to address particular device by internal ID when creating (registering) device 
account (described below). 

### Device Accounts

To access device resources the device owner should create (register) `device
account` record to store access credentials in internal database. For security
reasons account passwords are always persisted in encrypted form. It also means
these passwords require to be decrypted to access device.

Depending on user choice either internal (server configured) or custom (represented
on UI as `PIN`) secret is used for password encryption. PIN value itself is never
persisted. It makes it impossible to recover password without direct owner input.
This provides more flexibility for account owner to control access to own device:
setting or removing PIN (being stored in memory only encrypted way) resulting
the account became `unlocked` or `locked` accordingly.

Device accounts are identified by username, which must be unique per device.
Only registered user can set up device account. Only account owner can modify
and/or delete it.

On user password reset by administrator (see [User management](design-user-mgmt.md))
the passwords are also being reset for all the device accounts owned by affected user.
It prevents unauthorized access to device in a time window before owner sets new
password and regains access to own account records.

### Shared Resources

Device account owner can enable read-only access to exposed files
and folders by creating so called `share` records pointing to resource shared.
Resource exposure on a device itself is a _prerequisite_. It expected to be done
either using OS provided machanisms or via specialized software.

Each share record contains

- display name (for aestetic/organizational purpose)
- device account to be used to access the device
- path (in exposed tree structure) to shared resource
- scope of users to view and access the share.

User scope can be one of following:

- All - means any user including guests
- Registered - means only signed-in users (not guests)
- None - the share will be available for owner only

Share record can point either to a folder (also grants access to inner files and
subfolders) or to asingle file. Full set of details on share record is only
available to owner, for other users the sensitive information like account username
or path to shared resource is obfuscated.

If device account is deleted then all the associated share records will be
automatically deleted as well.

# Bookmarks

Bookmarks can simplify repeated access to same shared resource. Each `bookmark`
record contains:

- display name (for aestetic/organizational purpose)
- parent resource _reference_, which can be
    - either `device account` (for owner only)
    - or `share` (for any registered user)
- _relative_ path to bookmarked resource

Bookmarks are user based. It means each registered user (including
administrators) can view, edit or delete only bookmarks he owns. Guest
users have no access to bookmark related functionality.

If either parent device account or parent share record is deleted then all
the associated bookmark records will be deleted as well.

#### Server Local Resources

MyLAN server may run on same physical device where files and folders to share 
are allocated. It means no network protocol is required becouse the resources
are reachable via local filesystem.

Server local folders to share are configurable via server configuration (TBD).
The associated records are automatically created/synchronized on server start.

Device and account records associated with local filesystem are having no user
associated and never exposed outside, only local shares. 

#### Navigation and Shortcuts

System provides functionality to browse across the exposed resources using 
defined resource record as a starting point. Depending on reference type 
the resource is addressed one of the following ways:

- by device account (+ optional subtree path)
- by share (+ optional subtree path)
- by bookmark (+ optional subtree path)

While resources are managed via REST API and shared folder content is 
also delivered vi REST API the file content delivery may require different 
transport like binary or HLS stream. To make it possible to address
same resource via different endpoints the resource `shortcut` is used.

Shortcut is a string encoding of a resource location. The value is 
retrieved via REST API then used in non-REST URL to retrieve resource 
content. Both shortcut composition and decomposition are performed by
same Navigation Service (TBD) on a back-end. It makes encoding/decoding 
mechanism easy to maintain and upgrade if necessary. 





