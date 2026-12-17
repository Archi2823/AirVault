
package com.archi.airvault;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Map;

public class FirestoreService {

    private final FirebaseFirestore firestore;

    public FirestoreService() {
        firestore = FirebaseHelper.getFirestore();
    }

    public Task<DocumentSnapshot> getDocument(
            String collection,
            String documentId
    ) {
        return firestore.collection(collection)
                .document(documentId)
                .get();
    }

    public Task<QuerySnapshot> getCollection(String collection) {
        return firestore.collection(collection).get();
    }

    public Task<Void> setDocument(
            String collection,
            String documentId,
            Map<String, Object> data
    ) {
        return firestore.collection(collection)
                .document(documentId)
                .set(data);
    }

    public Task<String> addDocument(
            String collection,
            Map<String, Object> data
    ) {
        return firestore.collection(collection)
                .add(data)
                .continueWith(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException();
                    }

                    return task.getResult().getId();
                });
    }

    public Task<Void> updateDocument(
            String collection,
            String documentId,
            Map<String, Object> data
    ) {
        return firestore.collection(collection)
                .document(documentId)
                .update(data);
    }

    public Task<Void> deleteDocument(
            String collection,
            String documentId
    ) {
        return firestore.collection(collection)
                .document(documentId)
                .delete();
    }

    public Task<QuerySnapshot> queryEqualTo(
            String collection,
            String field,
            Object value
    ) {
        return firestore.collection(collection)
                .whereEqualTo(field, value)
                .get();
    }

    public Task<QuerySnapshot> queryArrayContains(
            String collection,
            String field,
            Object value
    ) {
        return firestore.collection(collection)
                .whereArrayContains(field, value)
                .get();
    }

    public Task<QuerySnapshot> getCollectionOrdered(
            String collection,
            String field,
            Query.Direction direction
    ) {
        return firestore.collection(collection)
                .orderBy(field, direction)
                .get();
    }

    public FirebaseFirestore getFirestore() {
        return firestore;
    }
}
