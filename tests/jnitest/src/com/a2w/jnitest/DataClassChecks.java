package com.a2w.jnitest;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothSocketException;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.bluetooth.le.TransportDiscoveryData;
import android.hardware.lights.LightsRequest;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.tech.MifareClassic;
import android.os.Parcel;
import android.os.ParcelUuid;
import android.os.Parcelable;
import android.os.ext.SdkExtensions;
import android.se.omapi.SEService;
import android.service.carrier.CarrierIdentifier;
import android.service.carrier.MessagePdu;
import android.util.Log;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

/** Data classes of absent hardware (Bluetooth LE, NFC, lights, secure elements, carriers) and SDK extensions. */
final class DataClassChecks {
  static final String TITLE = "Bluetooth, NFC and carrier data classes: parcels, builders, filters, NDEF records";

  static <T extends Parcelable> T roundTrip(T in, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = creator.createFromParcel(p);
    p.recycle();
    return out;
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // a device from a parcel (the page has no adapter to make one)
      Parcel p = Parcel.obtain();
      p.writeString("00:11:22:AA:BB:CC");
      p.writeInt(BluetoothDevice.ADDRESS_TYPE_PUBLIC);
      p.setDataPosition(0);
      BluetoothDevice dev = BluetoothDevice.CREATOR.createFromParcel(p);
      p.recycle();
      BluetoothDevice same = roundTrip(dev, BluetoothDevice.CREATOR);
      boolean device = "00:11:22:AA:BB:CC".equals(dev.getAddress()) && dev.equals(same) && dev.hashCode() == same.hashCode()
          && "00:11:22:AA:BB:CC".equals(dev.toString());   // target SDK below 34: the whole address
      b.append(device ? " device" : " device?" + dev);

      // scan settings, filters and results
      ParcelUuid heart = ParcelUuid.fromString("0000180d-0000-1000-8000-00805f9b34fb");
      ScanSettings ss = new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).setReportDelay(250).build();
      ScanSettings ss2 = roundTrip(ss, ScanSettings.CREATOR);
      byte[] adv = {2, 1, 6, 3, 3, 0x0d, 0x18, 5, 9, 'B', 'e', 'a', 't', 5, (byte) 0xff, 0x4c, 0x00, 1, 2};
      ScanRecord record = scanRecord(adv);
      ScanResult result = new ScanResult(dev, 1, 1, 0, 255, 0, -60, 100, record, 12345L);
      ScanFilter byService = new ScanFilter.Builder().setServiceUuid(heart).build();
      ScanFilter byName = new ScanFilter.Builder().setDeviceName("Other").build();
      ScanFilter byMaker = new ScanFilter.Builder().setManufacturerData(0x004c, new byte[] {1, 2}).build();
      ScanResult result2 = roundTrip(result, ScanResult.CREATOR);
      boolean scan = ss2.getScanMode() == ScanSettings.SCAN_MODE_LOW_LATENCY && ss2.getReportDelayMillis() == 250
          && record != null && "Beat".equals(record.getDeviceName()) && record.getServiceUuids().contains(heart)
          && Arrays.equals(record.getManufacturerSpecificData(0x004c), new byte[] {1, 2})
          && byService.matches(result) && !byName.matches(result) && byMaker.matches(result)
          && roundTrip(byService, ScanFilter.CREATOR).equals(byService)
          && result2.getRssi() == -60 && result2.getDevice().equals(dev) && result2.getTimestampNanos() == 12345L
          && "Beat".equals(result2.getScanRecord().getDeviceName());
      b.append(scan ? " scan" : " scan?" + record);

      // advertising data, GATT services and descriptors
      AdvertiseData ad = new AdvertiseData.Builder().addServiceUuid(heart).setIncludeDeviceName(true)
          .addManufacturerData(0x00e0, new byte[] {9}).build();
      BluetoothGattService svc = new BluetoothGattService(heart.getUuid(), BluetoothGattService.SERVICE_TYPE_PRIMARY);
      BluetoothGattCharacteristic ch = new BluetoothGattCharacteristic(UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb"),
          BluetoothGattCharacteristic.PROPERTY_NOTIFY, BluetoothGattCharacteristic.PERMISSION_READ);
      BluetoothGattDescriptor cccd = new BluetoothGattDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"),
          BluetoothGattDescriptor.PERMISSION_WRITE);
      ch.addDescriptor(cccd);
      svc.addCharacteristic(ch);
      boolean gatt = roundTrip(ad, AdvertiseData.CREATOR).equals(ad) && ad.getIncludeDeviceName()
          && svc.getCharacteristic(ch.getUuid()) == ch && ch.getService() == svc && cccd.getCharacteristic() == ch
          && Arrays.equals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE, new byte[] {1, 0})
          && Arrays.equals(BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE, new byte[] {0, 0})
          && new BluetoothSocketException(BluetoothSocketException.L2CAP_UNKNOWN).getErrorCode() == BluetoothSocketException.L2CAP_UNKNOWN
          && new TransportDiscoveryData(new byte[] {0x26, 1, 1, 1, 0x40}).getTransportBlocks().size() == 1;
      b.append(gatt ? " gatt" : " gatt?");

      // NDEF records and messages
      NdefRecord uri = NdefRecord.createUri("https://example.com/a");
      NdefRecord text = NdefRecord.createTextRecord("en", "hello");
      NdefMessage msg = new NdefMessage(uri, text);
      NdefMessage parsed = new NdefMessage(msg.toByteArray());
      boolean nfc = "https://example.com/a".equals(parsed.getRecords()[0].toUri().toString())
          && Arrays.equals(NdefRecord.RTD_TEXT, new byte[] {'T'}) && Arrays.equals(parsed.getRecords()[1].getType(), NdefRecord.RTD_TEXT)
          && roundTrip(msg, NdefMessage.CREATOR).equals(msg) && msg.getByteArrayLength() == msg.toByteArray().length
          && Arrays.equals(MifareClassic.KEY_NFC_FORUM, new byte[] {(byte) 0xD3, (byte) 0xF7, (byte) 0xD3, (byte) 0xF7, (byte) 0xD3, (byte) 0xF7});
      b.append(nfc ? " nfc" : " nfc?" + parsed.getRecords()[0].toUri());

      // carriers, lights, secure elements, SDK extensions
      CarrierIdentifier ci = new CarrierIdentifier(new byte[] {0x13, (byte) 0xF0, 0x14}, null, null);
      MessagePdu pdu = roundTrip(new MessagePdu(Collections.singletonList(new byte[] {1, 2, 3})), MessagePdu.CREATOR);
      boolean seRefused = false;
      SEService se = new SEService(t, Runnable::run, () -> { });
      try { se.getReaders(); } catch (IllegalStateException e) { seRefused = true; }
      int ext = SdkExtensions.getExtensionVersion(30);
      boolean misc = "310".equals(ci.getMcc()) && "41".equals(ci.getMnc()) && Arrays.equals(pdu.getPdus().get(0), new byte[] {1, 2, 3})
          && new LightsRequest.Builder().build().getLights().isEmpty() && !se.isConnected() && seRefused
          && ext == (android.os.Build.VERSION.SDK_INT >= 30 ? 13 : 0) && SdkExtensions.getExtensionVersion(SdkExtensions.AD_SERVICES) == 0;
      b.append(misc ? " misc" : " misc?" + ci + "|" + ext);

      t.check(TITLE, device && scan && gatt && nfc && misc, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "data classes", e);
      t.check(TITLE, false, b + " " + e);
    }
  }

  /** ScanRecord.parseFromBytes is hidden: reflection, as apps reach it */
  static ScanRecord scanRecord(byte[] bytes) throws Exception {
    return (ScanRecord) ScanRecord.class.getMethod("parseFromBytes", byte[].class).invoke(null, (Object) bytes);
  }
}
