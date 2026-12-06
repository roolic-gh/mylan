# Network Resources

< Back to [TOC](index.md)


The system operates with following resources:

- [Devices](#devices)
- [Device accounts](#device-accounts)
- Shared directories and files
- Bookmarks

### Devices

In the system **device** means phisical device within the network which shares files and folders via the OS defined mechanisms.

The device is identified by it's unique name (netbios name for SMB devices 
and hostname for NFS devices). Device expected to be bound to one or more 
IP addresses and single network protocol (SMB or NFS) it uses for remote access to shared resources.

If DHCP is used witin network the actual device addresses may change in time.
Keeping device list (with online status) and their addresses up-to-date is 
automated by Discovery Service (TBD). Device information can be also updated 
manually (via REST API for now) by administrator.

Network device list is available for all registered users so particular device
can be addressed (by internal id) in order to create (register) device account
(described below). In case device record is outdated it can be removed from 
database by administrator.

### Device Accounts

In order to access device data the device owner should create (register) **device
account** persisting access credentials in internal database. Taking into account
the security consideration the passwords are persisted in encrypted form, so these 
require decryption before authorization by device. 

Depending on user choice either internal (server configured) or custom (represented 
on UI as **PIN**) secret phrase is used for password encryption on account credentials 
persistence. PIN value itself is never persisted. It makes it impossible to recover 
password without direct owner input. This provides more flexibility for owner to
control access to own device via setting/removing PIN (being stored in memory only) 
resulting the account being effectively unlocked/locked (accordingly).

Device accounts are identified by username, which must be unique per device. 
Only registered user can register device account. Only account owner can modify 
and/or delete it. 

### Shared Directories and Files

TBD


