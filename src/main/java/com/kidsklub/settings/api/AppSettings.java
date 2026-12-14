package com.kidsklub.settings.api;

public interface AppSettings {

  String getString(String key);

  boolean getBoolean(String key);

  double getDecimal(String key);

  void saveOverride(String key, String value, String actor);

  void evictCache();
}