package main

import (
	"os"
	"path/filepath"
	"testing"
)

func TestMatchesSuffix(t *testing.T) {
	l := splitList("src,*.sh")
	for p, want := range map[string]bool{"src/a.java": true, "run.sh": true, "x/run.SH": true, "run.bat": false, "data/src.png": false} {
		if matches(p, l) != want {
			t.Errorf("%s: want %v", p, want)
		}
	}
}

func TestRemoveDroppedOnlySafeList(t *testing.T) {
	base := t.TempDir()
	for _, p := range []string{"src/a.java", "data/icon/1.png", "Config.properties"} {
		os.MkdirAll(filepath.Dir(filepath.Join(base, p)), 0o755)
		os.WriteFile(filepath.Join(base, p), []byte("x"), 0o644)
	}
	drop := []entry{{Path: "src/a.java"}, {Path: "data/icon/1.png"}, {Path: "Config.properties"}}
	removeDropped(base, drop, splitList("Config.properties"), splitList("src"))
	if _, err := os.Stat(filepath.Join(base, "src")); !os.IsNotExist(err) {
		t.Error("src phải bị xoá cả thư mục rỗng")
	}
	for _, p := range []string{"data/icon/1.png", "Config.properties"} {
		if _, err := os.Stat(filepath.Join(base, p)); err != nil {
			t.Error(p + " không được xoá")
		}
	}
}

func TestParseManifest(t *testing.T) {
	es, err := parseManifest("# 0123456789012345678901234567890123456789\nabc\t12\tdata/Lệnh a.txt\nbad line\n")
	if err != nil || ref != "0123456789012345678901234567890123456789" || len(es) != 1 || es[0].Size != 12 || es[0].Path != "data/Lệnh a.txt" || es[0].Sha != "abc" {
		t.Fatalf("%v %v %q", es, err, ref)
	}
	if _, err := parseManifest("<html>"); err == nil {
		t.Fatal("nhận nhầm trang lỗi")
	}
}

func TestNameserver(t *testing.T) {
	if s := nameserver("# Termux\nnameserver 8.8.8.8\nnameserver 8.8.4.4\n"); s != "8.8.8.8" {
		t.Fatal(s)
	}
	if s := nameserver("search x\n"); s != "" {
		t.Fatal(s)
	}
}
