import React, { useEffect, useState } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TouchableOpacity,
  TextInput,
  Modal,
  Alert,
} from 'react-native';
import { X, AlertTriangle, Bed, Car, Check, ChevronDown, ChevronUp, FileText, Fuel, LibraryBig, Map, Search, Stethoscope } from 'lucide-react-native';
import { GutterTheme } from '../theme/gradients';
import { Trip, TripFact } from '../types';
import { readTripNotes, writeTripNotes } from '../services/expeditionStorage';
import { GradientSurface } from '../components/GradientSurface';

interface Props {
  trip: Trip;
  onAskAi: (question: string) => void;
}

export const PackScreen: React.FC<Props> = ({ trip, onAskAi }) => {
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [customFacts, setCustomFacts] = useState<TripFact[]>([]);
  const [notesReady, setNotesReady] = useState(false);
  const [savingNote, setSavingNote] = useState(false);
  const [noteError, setNoteError] = useState<string | null>(null);
  useEffect(() => {
    let active = true;
    readTripNotes(trip.id).then(notes => {
      if (!active) return;
      setCustomFacts(notes);
      setNotesReady(true);
    }).catch(() => {
      if (active) setNoteError('Saved notes could not be opened.');
    });
    return () => { active = false; };
  }, [trip.id]);
  const [isAddModalVisible, setIsAddModalVisible] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newText, setNewText] = useState('');
  const [expanded, setExpanded] = useState<Record<string, boolean>>({});
  const [checkedItems, setCheckedItems] = useState<Record<string, boolean>>({});

  const categoryIcons = { ALL: LibraryBig, FUEL: Fuel, MEDICAL: Stethoscope, ROUTE: Map, HOTEL: Bed, TRANSPORT: Car, NOTES: FileText };
  const categories = ['ALL', 'FUEL', 'MEDICAL', 'ROUTE', 'HOTEL', 'TRANSPORT', 'NOTES'] as const;

  const allFacts = [...trip.facts, ...customFacts];

  const filteredFacts = allFacts.filter((f) => {
    const matchesCategory = selectedCategory === 'ALL' || f.category === selectedCategory;
    const q = searchQuery.toLowerCase().trim();
    const matchesQuery =
      !q || f.title.toLowerCase().includes(q) || f.text.toLowerCase().includes(q);
    return matchesCategory && matchesQuery;
  });

  const handleAddFact = async () => {
    if (savingNote || !notesReady) return;
    if (!newTitle.trim() || !newText.trim()) {
      Alert.alert('Missing Fields', 'Please enter both a title and details for your offline note.');
      return;
    }

    const fact: TripFact = {
      id: `custom-${Date.now()}`,
      title: newTitle.trim(),
      category: 'NOTES',
      text: newText.trim(),
    };

    setSavingNote(true);
    setNoteError(null);
    try {
      const updated = [fact, ...customFacts];
      await writeTripNotes(trip.id, updated);
      setCustomFacts(updated);
      setNewTitle('');
      setNewText('');
      setIsAddModalVisible(false);
    } catch {
      setNoteError('The note could not be saved. Try again.');
    } finally {
      setSavingNote(false);
    }
  };

  const toggleCheck = (id: string) => {
    setCheckedItems((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      {/* 1. VAULT READINESS BANNER */}
      <GradientSurface style={styles.vaultCard}>
        <View style={styles.vaultHeader}>
          <View style={styles.vaultIconBadge}>
            <LibraryBig size={22} color={GutterTheme.lime} />
          </View>
          <View style={styles.vaultHeaderInfo}>
            <Text style={styles.vaultTitle}>Travel Pack</Text>
            <Text style={styles.vaultSub}>
              {allFacts.length} available references
            </Text>
          </View>
          <TouchableOpacity
            style={styles.addNoteBtn}
            disabled={!notesReady} onPress={() => setIsAddModalVisible(true)}
            activeOpacity={0.8}
          >
            <Text style={styles.addNoteBtnText}>+ Add Note</Text>
          </TouchableOpacity>
        </View>

      </GradientSurface>

      {/* 2. EMERGENCY / SETTINGS CARD - DYNAMIC FOR ALL TRIPS */}
      <GradientSurface variant="danger" style={styles.emergencyCardCompact}>
        <View style={styles.emergencyHeaderCompact}>
          <AlertTriangle size={18} color={GutterTheme.terracotta} />
          <Text style={styles.emergencyTitleCompact}>Expedition Dead-Zone Radar & Alerts</Text>
        </View>
        <TouchableOpacity
          style={styles.emergencyActionBtnCompact}
          onPress={() => {
            const emergencyFacts = trip.facts.filter(f => /emergency|rescue|helpline|police|hospital/i.test(f.title + ' ' + f.text));
            const alertText = emergencyFacts.length > 0
              ? emergencyFacts.map(f => `${f.title}:\n${f.text}`).join('\n\n')
              : `Emergency Directory for ${trip.title}:\nRegional Emergency Hotline: 112 / Rescue Dispatch Service.`;
            Alert.alert('Rescue Directory', alertText);
          }}
        >
          <Text style={styles.emergencyActionTextCompact}>View Rescue Directory</Text>
        </TouchableOpacity>
      </GradientSurface>

      {noteError && <Text accessibilityLiveRegion="polite" style={styles.factBody}>{noteError}</Text>}
      <View style={styles.searchBar}>
        <Search size={18} color={GutterTheme.textMuted} />
        <TextInput
          style={styles.searchInput}
          placeholder="Search trip references"
          placeholderTextColor={GutterTheme.textMuted}
          value={searchQuery}
          onChangeText={setSearchQuery}
        />
        {searchQuery.length > 0 && (
          <TouchableOpacity onPress={() => setSearchQuery('')} style={styles.searchClearBtn}>
            <X size={17} color="#A3AFBD" />
          </TouchableOpacity>
        )}
      </View>

      {/* 3. CATEGORY FILTER PILLS */}
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        style={styles.catScroll}
        contentContainerStyle={styles.catContent}
      >
        {categories.map((cat) => {
          const isSelected = selectedCategory === cat;
          const Icon = categoryIcons[cat];
          return (
            <TouchableOpacity
              key={cat}
              style={[styles.catPill, isSelected && styles.catPillActive]}
              onPress={() => setSelectedCategory(cat)}
              activeOpacity={0.8}
            >
              <Icon size={15} color={isSelected ? GutterTheme.lime : GutterTheme.textMuted} />
              <Text style={[styles.catPillText, isSelected && styles.catPillTextActive]}>
                {cat}
              </Text>
            </TouchableOpacity>
          );
        })}
      </ScrollView>

      {/* 4. FACTS LIST */}
      <View style={styles.factsContainer}>
        {filteredFacts.length === 0 && <Text style={styles.factBody}>No references match your search.</Text>}
        {filteredFacts.map((fact) => {
          const isChecked = Boolean(checkedItems[fact.id]);
          const isExpanded = Boolean(expanded[fact.id]);
          return (
            <GradientSurface key={fact.id} style={styles.factCard}>
              <View style={styles.factHeader}>
                <View style={styles.categoryBadge}>
                  <Text style={styles.categoryText}>{fact.category}</Text>
                </View>

                <View style={styles.factHeaderRight}>
                  {fact.distanceKm !== undefined && (
                    <Text style={styles.distanceText}>km {fact.distanceKm}</Text>
                  )}
                  <TouchableOpacity
                    style={[styles.checkbox, isChecked && styles.checkboxChecked]}
                    onPress={() => toggleCheck(fact.id)}
                  >
                    {isChecked && <Check size={15} color={GutterTheme.textDark} />}
                  </TouchableOpacity>
                </View>
              </View>

              <Text style={[styles.factTitle, isChecked && styles.factTitleChecked]}>
                {fact.title}
              </Text>
              <TouchableOpacity accessibilityRole="button" accessibilityState={{ expanded: isExpanded }} style={{ minHeight: 44, flexDirection: 'row', gap: 8, alignItems: 'center' }} onPress={() => setExpanded(previous => ({ ...previous, [fact.id]: !isExpanded }))}>
                {isExpanded ? <ChevronUp size={16} color={GutterTheme.textMuted} /> : <ChevronDown size={16} color={GutterTheme.textMuted} />}<Text style={styles.factBody}>{isExpanded ? 'Hide details' : 'Read details'}</Text>
              </TouchableOpacity>
              {isExpanded && <Text selectable style={styles.factBody}>{fact.text}</Text>}

              <TouchableOpacity
                style={styles.askFactBtn}
                onPress={() => onAskAi(`Tell me more about ${fact.title} along ${trip.title}`)}
              >
                <Text style={styles.askFactText}> Ask Travel AI about this →</Text>
              </TouchableOpacity>
            </GradientSurface>
          );
        })}
      </View>

      {/* ADD NOTE MODAL */}
      <Modal visible={isAddModalVisible} transparent animationType="fade">
        <TouchableOpacity
          style={styles.modalOverlay}
          activeOpacity={1}
          onPress={() => setIsAddModalVisible(false)}
        >
          <View style={styles.modalCard}>
            <Text style={styles.modalTitle}>Add note</Text>{noteError && <Text accessibilityLiveRegion="polite" style={styles.factBody}>{noteError}</Text>}

            <TextInput
              style={styles.modalInput}
              placeholder="Title (e.g. Spare Clutch Cable Location)"
              placeholderTextColor={GutterTheme.textMuted}
              value={newTitle}
              onChangeText={setNewTitle}
            />

            <TextInput
              style={[styles.modalInput, styles.modalTextArea]}
              placeholder="Offline note details..."
              placeholderTextColor={GutterTheme.textMuted}
              value={newText}
              onChangeText={setNewText}
              multiline
            />

            <View style={styles.modalActions}>
              <TouchableOpacity
                style={styles.modalCancelBtn}
                onPress={() => setIsAddModalVisible(false)}
              >
                <Text style={styles.modalCancelText}>Cancel</Text>
              </TouchableOpacity>

              <TouchableOpacity
                style={styles.modalSaveBtn}
                disabled={savingNote} onPress={() => void handleAddFact()}
              >
                <Text style={styles.modalSaveText}>{savingNote ? 'Saving…' : 'Save note'}</Text>
              </TouchableOpacity>
            </View>
          </View>
        </TouchableOpacity>
      </Modal>
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: GutterTheme.obsidianDark,
  },
  content: {
    padding: 16,
    paddingBottom: 32,
  },
  vaultCard: {
    marginBottom: 14,
  },
  vaultHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    marginBottom: 12,
  },
  vaultIconBadge: {
    width: 40,
    height: 40,
    borderRadius: 12,
    backgroundColor: GutterTheme.emeraldTealDark,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: GutterTheme.emeraldTeal,
  },
  vaultIcon: {
    fontSize: 20,
  },
  vaultHeaderInfo: {
    flex: 1,
  },
  vaultTitle: {
    fontSize: 15,
    fontWeight: '900',
    color: GutterTheme.textLight,
  },
  vaultSub: {
    fontSize: 11,
    color: GutterTheme.textMuted,
    marginTop: 2,
  },
  addNoteBtn: {
    backgroundColor: GutterTheme.emeraldTeal,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 10,
  },
  addNoteBtnText: {
    fontSize: 11,
    fontWeight: '900',
    color: GutterTheme.obsidianDark,
  },
  vaultMetaRow: {
    flexDirection: 'row',
    backgroundColor: GutterTheme.obsidianDark,
    borderRadius: 12,
    padding: 10,
    justifyContent: 'space-between',
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  vaultMetaItem: {
    flex: 1,
  },
  vaultMetaLabel: {
    fontSize: 10,
    color: GutterTheme.textMuted,
    marginBottom: 2,
  },
  vaultMetaValue: {
    fontSize: 12,
    fontWeight: '800',
    color: GutterTheme.textLight,
  },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: GutterTheme.cardBg,
    borderRadius: 16,
    paddingHorizontal: 12,
    paddingVertical: 10,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
    marginBottom: 14,
  },
  searchIcon: {
    fontSize: 14,
    marginRight: 8,
  },
  searchInput: {
    flex: 1,
    fontSize: 12,
    color: GutterTheme.textLight,
    padding: 0,
  },
  searchClearBtn: {
    paddingHorizontal: 6,
  },
  searchClearText: {
    color: GutterTheme.textMuted,
    fontSize: 13,
  },
  catScroll: {
    maxHeight: 44,
    marginBottom: 14,
  },
  catContent: {
    gap: 8,
  },
  catPill: {
    flexDirection: 'row', alignItems: 'center', gap: 6, minHeight: 44,
    backgroundColor: GutterTheme.cardBg,
    borderRadius: 16,
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  catPillActive: {
    backgroundColor: GutterTheme.emeraldTeal,
    borderColor: GutterTheme.emeraldTeal,
  },
  catPillText: {
    fontSize: 11,
    fontWeight: '800',
    color: GutterTheme.textMuted,
  },
  catPillTextActive: {
    color: GutterTheme.obsidianDark,
  },
  factsContainer: {
    gap: 12,
    marginBottom: 18,
  },
  factCard: {},
  factHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 8,
  },
  categoryBadge: {
    backgroundColor: GutterTheme.emeraldTealDark,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: GutterTheme.emeraldTeal,
  },
  categoryText: {
    fontSize: 10,
    fontWeight: '900',
    color: GutterTheme.emeraldTeal,
  },
  factHeaderRight: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  distanceText: {
    fontSize: 11,
    color: GutterTheme.textMuted,
    fontWeight: '700',
  },
  checkbox: {
    width: 20,
    height: 20,
    borderRadius: 6,
    borderWidth: 1.5,
    borderColor: GutterTheme.emeraldTeal,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: GutterTheme.obsidianDark,
  },
  checkboxChecked: {
    backgroundColor: GutterTheme.emeraldTeal,
  },
  checkmark: {
    fontSize: 12,
    fontWeight: '900',
    color: GutterTheme.obsidianDark,
  },
  factTitle: {
    fontSize: 14,
    fontWeight: '900',
    color: GutterTheme.textLight,
    marginBottom: 6,
  },
  factTitleChecked: {
    textDecorationLine: 'line-through',
    opacity: 0.6,
  },
  factBody: {
    fontSize: 12,
    color: GutterTheme.textMuted,
    lineHeight: 18,
    marginBottom: 12,
  },
  askFactBtn: {
    alignSelf: 'flex-start',
    backgroundColor: GutterTheme.emeraldTealGlow,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: GutterTheme.emeraldTeal,
  },
  askFactText: {
    fontSize: 11,
    color: GutterTheme.emeraldTeal,
    fontWeight: '900',
  },
  emergencyCardCompact: {
    padding: 12,
    marginBottom: 14,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    borderRadius: 16,
  },
  emergencyHeaderCompact: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    flex: 1,
  },
  emergencyTitleCompact: {
    fontSize: 12,
    fontWeight: '800',
    color: GutterTheme.terracotta,
    flexShrink: 1,
  },
  emergencyActionBtnCompact: {
    backgroundColor: 'rgba(239, 68, 68, 0.1)',
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(239, 68, 68, 0.3)',
  },
  emergencyActionTextCompact: {
    color: GutterTheme.terracotta,
    fontSize: 10,
    fontWeight: '900',
  },
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(7, 13, 11, 0.85)',
    justifyContent: 'center',
    padding: 24,
  },
  modalCard: {
    backgroundColor: GutterTheme.obsidianMid,
    borderRadius: 24,
    padding: 20,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
  },
  modalTitle: {
    fontSize: 16,
    fontWeight: '900',
    color: GutterTheme.textLight,
    marginBottom: 16,
  },
  modalInput: {
    backgroundColor: GutterTheme.obsidianDark,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: GutterTheme.cardBorder,
    paddingHorizontal: 14,
    paddingVertical: 10,
    fontSize: 13,
    color: GutterTheme.textLight,
    marginBottom: 12,
  },
  modalTextArea: {
    height: 90,
    textAlignVertical: 'top',
  },
  modalActions: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
    gap: 10,
  },
  modalCancelBtn: {
    paddingHorizontal: 14,
    paddingVertical: 10,
  },
  modalCancelText: {
    color: GutterTheme.textMuted,
    fontWeight: '800',
    fontSize: 12,
  },
  modalSaveBtn: {
    backgroundColor: GutterTheme.emeraldTeal,
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderRadius: 12,
  },
  modalSaveText: {
    color: GutterTheme.obsidianDark,
    fontWeight: '900',
    fontSize: 12,
  },
});
