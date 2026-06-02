package com.smartcache.eviction;

import java.util.HashMap;
import java.util.Map;

/**
 * Least Recently Used (LRU) eviction policy.
 *
 * <p>Uses a custom doubly-linked list with a {@link HashMap} for O(1) access, reorder, and eviction.
 * The head of the list is the least recently used entry; the tail is the most recently used.</p>
 *
 * @param <K> the type of cache keys
 */
public class LRUEvictionPolicy<K> implements EvictionPolicy<K> {

    private final Map<K, Node<K>> nodeMap;
    private final Node<K> head;
    private final Node<K> tail;

    /** Creates a new LRU eviction policy with empty tracking structures. */
    public LRUEvictionPolicy() {
        this.nodeMap = new HashMap<>();
        this.head = new Node<>(null);
        this.tail = new Node<>(null);
        head.next = tail;
        tail.prev = head;
    }

    /**
     * {@inheritDoc}
     * <p>If the key already exists, moves it to the tail (most recent).
     * If the key is new, creates a new node at the tail.</p>
     */
    @Override
    public void keyAccessed(K key) {
        if (nodeMap.containsKey(key)) {
            Node<K> node = nodeMap.get(key);
            removeNode(node);
            addToTail(node);
        } else {
            Node<K> node = new Node<>(key);
            addToTail(node);
            nodeMap.put(key, node);
        }
    }

    /**
     * {@inheritDoc}
     * <p>Removes and returns the key at the head of the list (least recently used).</p>
     */
    @Override
    public K evict() {
        if (head.next == tail) return null;
        Node<K> lru = head.next;
        removeNode(lru);
        nodeMap.remove(lru.key);
        return lru.key;
    }

    /** {@inheritDoc} */
    @Override
    public void remove(K key) {
        Node<K> node = nodeMap.remove(key);
        if (node != null) {
            removeNode(node);
        }
    }

    /** Inserts a node just before the dummy tail (most recent position). */
    private void addToTail(Node<K> node) {
        node.prev = tail.prev;
        node.next = tail;
        tail.prev.next = node;
        tail.prev = node;
    }

    /** Unlinks a node from the doubly-linked list. */
    private void removeNode(Node<K> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    /** Internal doubly-linked list node. */
    private static class Node<K> {
        K key;
        Node<K> prev;
        Node<K> next;

        Node(K key) {
            this.key = key;
        }
    }
}
