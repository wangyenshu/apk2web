package com.a2w.jnitest;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.Intent;

/** the manifest's android:appComponentFactory: counts what the platform makes through it */
public class TestComponentFactory extends AppComponentFactory {
  static int applications, activities, providers, receivers, services;
  static String lastActivity;

  @Override public Application instantiateApplication(ClassLoader cl, String className)
      throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    applications++;
    return super.instantiateApplication(cl, className);
  }
  @Override public Activity instantiateActivity(ClassLoader cl, String className, Intent intent)
      throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    activities++;
    lastActivity = className;
    return super.instantiateActivity(cl, className, intent);
  }
  @Override public ContentProvider instantiateProvider(ClassLoader cl, String className)
      throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    providers++;
    return super.instantiateProvider(cl, className);
  }
  @Override public BroadcastReceiver instantiateReceiver(ClassLoader cl, String className, Intent intent)
      throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    receivers++;
    return super.instantiateReceiver(cl, className, intent);
  }
  @Override public android.app.Service instantiateService(ClassLoader cl, String className, Intent intent)
      throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    services++;
    return super.instantiateService(cl, className, intent);
  }
}
